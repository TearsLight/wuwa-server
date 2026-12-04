package com.imzako.wuwa.gateway;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.DatagramChannel;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import com.imzako.wuwa.login.GameLoginBridge;

@Component
@ConditionalOnProperty(name = "wuwa.native-gateway.enabled", havingValue = "true")
public final class NativeGameGateway implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(NativeGameGateway.class);
    private static final int RECEIVE_CAPACITY = 65_535;
    private static final int KCP_OVERHEAD = 24;
    private static final byte KRKCP_SYN = (byte) 0xED;
    private static final byte KRKCP_ACK = (byte) 0xEE;

    private final GameLoginBridge loginBridge;
    private final NativePlayerSnapshotService playerSnapshots;
    private final NativeGameStaticData staticData;
    private final NativeGachaService gachaService;
    private final NativeReconnectRegistry reconnectRegistry;
    private final String host;
    private final int port;
    private final Resource clientPublicKey;
    private final AtomicBoolean running = new AtomicBoolean();
    private final AtomicInteger nextConversationId = new AtomicInteger(1);
    private final Map<Integer, NativeGameSession> sessions = new HashMap<>();

    private DatagramChannel channel;
    private Selector selector;
    private Thread worker;
    private ClientKeyEncryptor keyEncryptor;

    public NativeGameGateway(
            GameLoginBridge loginBridge,
            NativePlayerSnapshotService playerSnapshots,
            NativeGameStaticData staticData,
            NativeGachaService gachaService,
            NativeReconnectRegistry reconnectRegistry,
            @Value("${wuwa.gateway-host}") String host,
            @Value("${wuwa.gateway-port}") int port,
            @Value("${wuwa.native-gateway.client-public-key}") Resource clientPublicKey) {
        this.loginBridge = loginBridge;
        this.playerSnapshots = playerSnapshots;
        this.staticData = staticData;
        this.gachaService = gachaService;
        this.reconnectRegistry = reconnectRegistry;
        this.host = host;
        this.port = port;
        this.clientPublicKey = clientPublicKey;
    }

    @Override
    public synchronized void start() {
        if (running.get()) {
            return;
        }
        try {
            byte[] encodedKey = clientPublicKey.getInputStream().readAllBytes();
            byte[] derKey = Base64.getMimeDecoder().decode(new String(encodedKey, StandardCharsets.US_ASCII));
            keyEncryptor = new ClientKeyEncryptor(derKey);

            selector = Selector.open();
            channel = DatagramChannel.open();
            channel.configureBlocking(false);
            channel.bind(new InetSocketAddress(host, port));
            channel.register(selector, SelectionKey.OP_READ);
        } catch (IOException | RuntimeException exception) {
            closeNetworkResources();
            throw new IllegalStateException(
                    "Unable to start the native Java game gateway at " + host + ":" + port,
                    exception);
        }

        running.set(true);
        worker = Thread.ofPlatform().name("wuwa-native-gateway").daemon(false).start(this::runLoop);
        log.info("GAME_UDP_NATIVE listening host={} port={} implementation=java", host, port);
    }

    private void runLoop() {
        ByteBuffer input = ByteBuffer.allocateDirect(RECEIVE_CAPACITY);
        while (running.get()) {
            try {
                selector.select(10);
                input.clear();
                SocketAddress source;
                while ((source = channel.receive(input)) != null) {
                    input.flip();
                    byte[] packet = new byte[input.remaining()];
                    input.get(packet);
                    handlePacket((InetSocketAddress) source, packet);
                    input.clear();
                }
                updateSessions();
            } catch (IOException | RuntimeException exception) {
                if (running.get()) {
                    log.error("GAME_UDP_NATIVE loop failure", exception);
                }
            }
        }
        closeAllSessions();
    }

    private void handlePacket(InetSocketAddress source, byte[] packet) throws IOException {
        if (packet.length == 35 && packet[0] == KRKCP_SYN) {
            createSession(source);
            return;
        }
        if (packet.length < KCP_OVERHEAD) {
            log.debug("GAME_UDP_NATIVE ignored short datagram remote={} bytes={}", source, packet.length);
            return;
        }

        int conversationId = ByteBuffer.wrap(packet, 0, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
        NativeGameSession session = sessions.get(conversationId);
        if (session == null || !session.remote().equals(source)) {
            log.debug(
                    "GAME_UDP_NATIVE ignored unknown session conv={} remote={}",
                    Integer.toUnsignedString(conversationId),
                    source);
            return;
        }
        session.input(packet);
    }

    private void createSession(InetSocketAddress source) throws IOException {
        sessions.values().removeIf(existing -> {
            if (!existing.remote().equals(source)) {
                return false;
            }
            existing.close();
            return true;
        });

        int conversationId = allocateConversationId();
        NativeGameSession session = new NativeGameSession(
                conversationId,
                source,
                channel,
                keyEncryptor,
                loginBridge::consume,
                playerSnapshots,
                staticData,
                gachaService,
                reconnectRegistry);
        sessions.put(conversationId, session);

        ByteBuffer acknowledgement = ByteBuffer.allocate(5).order(ByteOrder.LITTLE_ENDIAN);
        acknowledgement.put(KRKCP_ACK).putInt(conversationId).flip();
        channel.send(acknowledgement, source);
        log.info(
                "GAME_UDP_HANDSHAKE remote={} conv={} activeSessions={}",
                source,
                Integer.toUnsignedString(conversationId),
                sessions.size());
    }

    private int allocateConversationId() {
        for (;;) {
            int candidate = nextConversationId.getAndUpdate(current -> current == -1 ? 1 : current + 1);
            if (candidate != 0 && !sessions.containsKey(candidate)) {
                return candidate;
            }
        }
    }

    private void updateSessions() {
        long now = System.nanoTime();
        Iterator<Map.Entry<Integer, NativeGameSession>> iterator = sessions.entrySet().iterator();
        while (iterator.hasNext()) {
            NativeGameSession session = iterator.next().getValue();
            try {
                session.update();
                if (!session.expired(now)) {
                    continue;
                }
            } catch (IOException | RuntimeException exception) {
                log.warn(
                        "GAME_UDP_SESSION closing uid={} conv={}",
                        session.playerUid(),
                        Integer.toUnsignedString(session.conversationId()),
                        exception);
            }
            session.close();
            iterator.remove();
        }
    }

    public GatewayStatus status() {
        return new GatewayStatus(running.get(), host, port, sessions.size());
    }

    @Override
    public synchronized void stop() {
        if (!running.getAndSet(false)) {
            return;
        }
        if (selector != null) {
            selector.wakeup();
        }
        if (worker != null) {
            try {
                worker.join(5_000);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
        closeAllSessions();
        closeNetworkResources();
        log.info("GAME_UDP_NATIVE stopped host={} port={}", host, port);
    }

    private void closeAllSessions() {
        sessions.values().forEach(NativeGameSession::close);
        sessions.clear();
    }

    private void closeNetworkResources() {
        if (channel != null) {
            try {
                channel.close();
            } catch (IOException ignored) {
                // Best-effort shutdown.
            }
            channel = null;
        }
        if (selector != null) {
            try {
                selector.close();
            } catch (IOException ignored) {
                // Best-effort shutdown.
            }
            selector = null;
        }
    }

    @Override
    public boolean isRunning() {
        return running.get();
    }

    @Override
    public int getPhase() {
        return Integer.MAX_VALUE - 100;
    }

    public record GatewayStatus(boolean running, String host, int port, int activeSessions) {
    }
}
