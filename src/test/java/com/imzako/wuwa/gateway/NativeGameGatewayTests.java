package com.imzako.wuwa.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.Duration;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import com.imzako.wuwa.login.GameLoginBridge;

class NativeGameGatewayTests {

    @Test
    void ownsUdpPortAndCompletesKrKcpHandshake() throws Exception {
        int port = availablePort();
        NativeGameGateway gateway = new NativeGameGateway(
                mock(GameLoginBridge.class),
                mock(NativePlayerSnapshotService.class),
                mock(NativeGameStaticData.class),
                mock(NativeGachaService.class),
                new NativeReconnectRegistry(),
                "127.0.0.1",
                port,
                new ClassPathResource("gateway/client_public_key.der.b64"));

        gateway.start();
        try (DatagramSocket client = new DatagramSocket()) {
            client.setSoTimeout((int) Duration.ofSeconds(2).toMillis());
            byte[] syn = new byte[35];
            syn[0] = (byte) 0xED;
            client.send(new DatagramPacket(
                    syn,
                    syn.length,
                    new InetSocketAddress(InetAddress.getLoopbackAddress(), port)));

            byte[] response = new byte[5];
            DatagramPacket packet = new DatagramPacket(response, response.length);
            client.receive(packet);

            assertThat(packet.getLength()).isEqualTo(5);
            assertThat(response[0]).isEqualTo((byte) 0xEE);
            assertThat(ByteBuffer.wrap(response, 1, 4).order(ByteOrder.LITTLE_ENDIAN).getInt())
                    .isPositive();
            assertThat(gateway.status().activeSessions()).isEqualTo(1);
        } finally {
            gateway.stop();
        }
    }

    @Test
    void negotiatesProtocolKeyOverRealUdpAndKcp() throws Exception {
        int port = availablePort();
        NativeGameGateway gateway = new NativeGameGateway(
                mock(GameLoginBridge.class),
                mock(NativePlayerSnapshotService.class),
                mock(NativeGameStaticData.class),
                mock(NativeGachaService.class),
                new NativeReconnectRegistry(),
                "127.0.0.1",
                port,
                new ClassPathResource("gateway/client_public_key.der.b64"));

        gateway.start();
        try (DatagramSocket client = new DatagramSocket()) {
            client.setSoTimeout((int) Duration.ofSeconds(2).toMillis());
            byte[] syn = new byte[35];
            syn[0] = (byte) 0xED;
            send(client, port, syn);

            byte[] acknowledgement = receive(client);
            int conversationId = ByteBuffer.wrap(acknowledgement, 1, 4)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .getInt();
            byte[] request = new GameFrameCodec().encode(
                    new GameFrame(GameFrame.Type.REQUEST, 1, 17, 111, new byte[0]),
                    null);
            send(client, port, kcpPush(conversationId, request));

            GameFrameCodec.Accumulator frames = new GameFrameCodec.Accumulator();
            GameFrame response = null;
            long deadline = System.nanoTime() + Duration.ofSeconds(2).toNanos();
            while (response == null && System.nanoTime() < deadline) {
                byte[] datagram = receive(client);
                appendKcpPushPayloads(datagram, frames);
                byte[] body = frames.poll();
                if (body != null) {
                    response = new GameFrameCodec().decode(body, null);
                }
            }

            assertThat(response).isNotNull();
            assertThat(response.type()).isEqualTo(GameFrame.Type.RESPONSE);
            assertThat(response.rpcId()).isEqualTo(17);
            assertThat(response.messageId()).isEqualTo(112);
            assertThat(ProtoWire.integer(response.payload(), 2)).isEqualTo(2);
            assertThat(ProtoWire.bytes(response.payload(), 3)).hasSize(256);
        } finally {
            gateway.stop();
        }
    }

    private static void send(DatagramSocket client, int port, byte[] data) throws Exception {
        client.send(new DatagramPacket(
                data,
                data.length,
                new InetSocketAddress(InetAddress.getLoopbackAddress(), port)));
    }

    private static byte[] receive(DatagramSocket client) throws Exception {
        byte[] data = new byte[65_535];
        DatagramPacket packet = new DatagramPacket(data, data.length);
        client.receive(packet);
        return Arrays.copyOf(data, packet.getLength());
    }

    private static byte[] kcpPush(int conversationId, byte[] payload) {
        return ByteBuffer.allocate(24 + payload.length)
                .order(ByteOrder.LITTLE_ENDIAN)
                .putInt(conversationId)
                .put((byte) 81)
                .put((byte) 0)
                .putShort((short) 128)
                .putInt(0)
                .putInt(0)
                .putInt(0)
                .putInt(payload.length)
                .put(payload)
                .array();
    }

    private static void appendKcpPushPayloads(
            byte[] datagram,
            GameFrameCodec.Accumulator frames) {
        ByteBuffer input = ByteBuffer.wrap(datagram).order(ByteOrder.LITTLE_ENDIAN);
        ByteArrayOutputStream payloads = new ByteArrayOutputStream();
        while (input.remaining() >= 24) {
            input.getInt();
            int command = Byte.toUnsignedInt(input.get());
            input.get();
            input.getShort();
            input.getInt();
            input.getInt();
            input.getInt();
            int length = input.getInt();
            if (length < 0 || length > input.remaining()) {
                throw new IllegalArgumentException("Malformed KCP datagram");
            }
            byte[] payload = new byte[length];
            input.get(payload);
            if (command == 81) {
                payloads.writeBytes(payload);
            }
        }
        frames.append(payloads.toByteArray());
    }

    private static int availablePort() throws Exception {
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        }
    }
}
