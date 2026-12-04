package com.imzako.wuwa.gateway;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.DatagramChannel;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.imzako.wuwa.assets.AssetException;
import com.imzako.wuwa.assets.AssetTransactionService;
import com.imzako.wuwa.assets.GachaStaticData;
import com.imzako.wuwa.assets.GachaTransactionService;

import io.jpower.kcp.netty.Kcp;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

final class NativeGameSession implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(NativeGameSession.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private static final int PROTO_KEY_REQUEST = 111;
    private static final int PROTO_KEY_RESPONSE = 112;
    private static final int LOGIN_REQUEST = 103;
    private static final int LOGIN_RESPONSE = 104;
    private static final int ENTER_GAME_REQUEST = 105;
    private static final int ENTER_GAME_RESPONSE = 106;
    private static final int RECONNECT_REQUEST = 107;
    private static final int RECONNECT_RESPONSE = 108;
    private static final int PUSH_DATA_COMPLETE_NOTIFY = 113;
    private static final int BASIC_INFO_NOTIFY = 15380;
    private static final int PUSH_CONTEXT_ID_NOTIFY = 16119;
    private static final int JOIN_SCENE_NOTIFY = 18559;
    private static final int AFTER_JOIN_SCENE_NOTIFY = 22156;
    private static final int SWITCH_BATTLE_MODE_NOTIFY = 24226;
    private static final int ROLE_LIST_NOTIFY = 18368;
    private static final int EXPLORE_TOOL_ALL_NOTIFY = 27129;
    private static final int VISION_EXPLORE_SKILL_NOTIFY = 15314;
    private static final int TIME_CHECK_NOTIFY = 20474;
    private static final int UPDATE_FORMATION_NOTIFY = 23626;
    private static final int FORMATION_ATTR_NOTIFY = 26658;
    private static final int INFRASTRUCTURE_ROAD_NOTIFY = 16869;
    private static final int FUNC_OPEN_NOTIFY = 23390;
    private static final int ROLE_CONFIG_INFO_NOTIFY = 18250;
    private static final int ITEM_PKG_OPEN_NOTIFY = 29428;
    private static final int ENERGY_UPDATE_NOTIFY = 19527;
    private static final int NORMAL_ITEM_UPDATE_NOTIFY = 20661;
    private static final int NORMAL_ITEM_REQUEST = 22983;
    private static final int NORMAL_ITEM_RESPONSE = 22445;
    private static final int WEAPON_ITEM_REQUEST = 25468;
    private static final int WEAPON_ITEM_RESPONSE = 27089;
    private static final int PHANTOM_ITEM_REQUEST = 24659;
    private static final int PHANTOM_ITEM_RESPONSE = 26275;
    private static final int GET_FORMATION_DATA_REQUEST = 17698;
    private static final int GET_FORMATION_DATA_RESPONSE = 22433;
    private static final int ENERGY_SYNC_REQUEST = 24596;
    private static final int ENERGY_SYNC_RESPONSE = 18125;
    private static final int ROLE_CHANGE_UNLOCK_NOTIFY = 26358;
    private static final int ENTITY_ACTIVE_REQUEST = 28481;
    private static final int ENTITY_ACTIVE_RESPONSE = 26702;
    private static final int COMBAT_SEND_PACK_REQUEST = 19470;
    private static final int COMBAT_SEND_PACK_RESPONSE = 20332;
    private static final int ENTER_AREA_REQUEST = 28495;
    private static final int ENTER_AREA_RESPONSE = 23858;
    private static final int BUTTON_STATE_REQUEST = 26588;
    private static final int BUTTON_STATE_RESPONSE = 19953;
    private static final int ENTITY_POSITION_REQUEST = 16467;
    private static final int ENTITY_POSITION_RESPONSE = 25394;
    private static final int UPDATE_VOXEL_ENV_REQUEST = 18071;
    private static final int UPDATE_VOXEL_ENV_RESPONSE = 21932;
    private static final int ADVENTURE_MANUAL_REQUEST = 26238;
    private static final int ADVENTURE_MANUAL_RESPONSE = 23292;
    private static final int ADVENTURE_MANUAL_DATA_REQUEST = 29621;
    private static final int ADVENTURE_MANUAL_DATA_RESPONSE = 17876;
    private static final int WEEKLY_FRAMEWORK_INFO_REQUEST = 16625;
    private static final int WEEKLY_FRAMEWORK_INFO_RESPONSE = 19130;
    private static final int TOWER_REQUEST = 20908;
    private static final int TOWER_RESPONSE = 16485;
    private static final int TELEPORT_DATA_REQUEST = 22238;
    private static final int TELEPORT_DATA_RESPONSE = 18941;
    private static final int TELEPORT_TRANSFER_REQUEST = 29918;
    private static final int TELEPORT_TRANSFER_RESPONSE = 24923;
    private static final int TELEPORT_NOTIFY = 18633;
    private static final int LEAVE_SCENE_NOTIFY = 28361;
    private static final int TIME_CHECK_REQUEST = 28306;
    private static final int TIME_CHECK_RESPONSE = 17250;
    private static final int PRIVATE_CHAT_DATA_REQUEST = 16343;
    private static final int PRIVATE_CHAT_DATA_RESPONSE = 19466;
    private static final int PRIVATE_CHAT_HISTORY_REQUEST = 23362;
    private static final int PRIVATE_CHAT_HISTORY_RESPONSE = 29725;
    private static final int PRIVATE_CHAT_HISTORY_NOTIFY = 24594;
    private static final int PRIVATE_CHAT_REQUEST = 23483;
    private static final int PRIVATE_CHAT_RESPONSE = 16640;
    private static final int PRIVATE_MESSAGE_NOTIFY = 24284;
    private static final int TUTORIAL_UNLOCK_REQUEST = 26906;
    private static final int TUTORIAL_UNLOCK_RESPONSE = 21973;
    private static final int PAY_INFO_REQUEST = 18331;
    private static final int PAY_INFO_RESPONSE = 25815;
    private static final int PAY_SHOP_INFO_REQUEST = 20758;
    private static final int PAY_SHOP_INFO_RESPONSE = 25954;
    private static final int ACTIVITY_REQUEST = 24675;
    private static final int ACTIVITY_RESPONSE = 24041;
    private static final int ALL_MSG_REQUEST = 15653;
    private static final int ALL_MSG_RESPONSE = 23875;
    private static final int QUEST_REVIEW_DATA_REQUEST = 24599;
    private static final int QUEST_REVIEW_DATA_RESPONSE = 16788;
    private static final int QUEST_LIST_NOTIFY = 23759;
    private static final int TRACE_QUEST_NOTIFY = 26198;
    private static final int BEHAVIOR_TREE_INFO_NOTIFY = 27985;
    private static final int BEHAVIOR_TREE_DELETE_NOTIFY = 27847;
    private static final int UPDATE_CHILD_QUEST_NODE_STATUS_NOTIFY = 20398;
    private static final int QUEST_FINISH_LIST_NOTIFY = 17000;
    private static final int UNLOCK_SKIN_DATA_NOTIFY = 21360;
    private static final int MOVE_PACKAGE_PUSH = 24756;
    private static final int TIME_STOP_PUSH = 23351;
    private static final int ENTITY_ON_LANDED_REQUEST = 25532;
    private static final int ENTITY_ON_LANDED_RESPONSE = 17811;
    private static final int MAP_UNLOCK_FIELD_INFO_REQUEST = 23298;
    private static final int MAP_UNLOCK_FIELD_INFO_RESPONSE = 24181;
    private static final int MAP_UNLOCK_DATA_NOTIFY = 29652;
    private static final int MAP_TRACE_INFO_REQUEST = 22743;
    private static final int MAP_TRACE_INFO_RESPONSE = 28319;
    private static final int MAP_TRACE_REQUEST = 17647;
    private static final int MAP_TRACE_RESPONSE = 22948;
    private static final int MAP_CANCEL_TRACE_REQUEST = 29421;
    private static final int MAP_CANCEL_TRACE_RESPONSE = 29919;
    private static final int MAP_MARK_REQUEST = 18642;
    private static final int MAP_MARK_RESPONSE = 27926;
    private static final int MAP_MARK_ADD_NOTIFY = 28060;
    private static final int MAP_MARK_INFO_NOTIFY = 16185;
    private static final int REMOVE_MAP_MARK_REQUEST = 15669;
    private static final int REMOVE_MAP_MARK_RESPONSE = 24173;
    private static final int EXPLORE_PROGRESS_REQUEST = 19237;
    private static final int EXPLORE_PROGRESS_RESPONSE = 26475;
    private static final int EXPLORE_LEVEL_NOTIFY = 26692;
    private static final int EXPLORE_PROGRESS_REWARD_IDS_NOTIFY = 18889;
    private static final int COUNTRY_EXPLORE_SCORE_INFO_REQUEST = 25855;
    private static final int COUNTRY_EXPLORE_SCORE_INFO_RESPONSE = 19799;
    private static final int MULTI_EXPLORE_SCORE_REWARD_REQUEST = 18094;
    private static final int MULTI_EXPLORE_SCORE_REWARD_RESPONSE = 15959;
    private static final int RECEIVE_AREA_STAGE_REWARD_REQUEST = 17400;
    private static final int RECEIVE_AREA_STAGE_REWARD_RESPONSE = 25710;
    private static final int TOWER_SEASON_UPDATE_REQUEST = 20997;
    private static final int TOWER_SEASON_UPDATE_RESPONSE = 18739;
    private static final int DARK_COAST_DELIVERY_REQUEST = 29597;
    private static final int DARK_COAST_DELIVERY_RESPONSE = 20782;
    private static final int INFR_V2_INFO_REQUEST = 21305;
    private static final int INFR_V2_INFO_RESPONSE = 17321;
    private static final int FORGE_INFO_REQUEST = 23896;
    private static final int FORGE_INFO_RESPONSE = 28293;
    private static final int UPDATE_FORMATION_REQUEST = 18636;
    private static final int UPDATE_FORMATION_RESPONSE = 25651;
    private static final int UPDATE_GROUP_FORMATION_NOTIFY = 17286;
    private static final int ENTITY_ADD_NOTIFY = 25185;
    private static final int ENTITY_REMOVE_NOTIFY = 17769;
    private static final int GACHA_INFO_REQUEST = 28888;
    private static final int GACHA_INFO_RESPONSE = 18695;
    private static final int GACHA_REQUEST = 25270;
    private static final int GACHA_RESPONSE = 19056;
    private static final int GACHA_USE_POOL_REQUEST = 21879;
    private static final int GACHA_USE_POOL_RESPONSE = 25952;
    private static final int GACHA_POOL_DETAIL_REQUEST = 28380;
    private static final int GACHA_POOL_DETAIL_RESPONSE = 26540;
    private static final int WEAPON_ITEM_ADD_NOTIFY = 24339;

    private static final int ERR_GACHA_POOL_CONFIG_NOT_FOUND = 1_400_031;
    private static final int ERR_GACHA_POOL_NOT_BELONG_TO_GACHA = 1_400_035;
    private static final int ERR_GACHA_TIMES_NOT_SUPPORTED = 1_400_037;
    private static final int ERR_COUPON_NOT_ENOUGH = 1_400_068;
    private static final int ERR_FORMATION_UNKNOWN = 300_005;
    private static final int CHAT_BOT_UID = 1337;
    private static final String CHAT_BOT_GREETING = "use \"help\" to get a list of commands.";

    private static final int[] EMPTY_INITIAL_PUSHES = {
            18981, 22077, 27555, 15335, 19044,
            19789, 23542, 17560, 26386, 25021, 22267, 18595,
            20701, 21690, 16449, 29874, 27306, 24801,
            19733, 16513
    };

    private final int conversationId;
    private final InetSocketAddress remote;
    private final DatagramChannel channel;
    private final Kcp kcp;
    private final GameFrameCodec codec = new GameFrameCodec();
    private final GameFrameCodec.Accumulator accumulator = new GameFrameCodec.Accumulator();
    private final ClientKeyEncryptor keyEncryptor;
    private final Function<String, Long> ticketConsumer;
    private final NativePlayerSnapshotService playerSnapshots;
    private final NativeGameStaticData staticData;
    private final NativeGachaService gachaService;
    private final NativeReconnectRegistry reconnectRegistry;
    private final long startedAtNanos = System.nanoTime();

    private long lastReceiveNanos = startedAtNanos;
    private long serverSequence;
    private byte[] sessionKey;
    private Long playerUid;
    private NativePlayerSnapshotService.PlayerSnapshot playerSnapshot;
    private boolean authenticated;
    private float timeDilation = 1.0f;
    private long sceneFlowTimestampMs = Instant.now().toEpochMilli();
    private long sceneFlowChangedNanos = System.nanoTime();
    private final Set<Integer> trackedMapMarks = new LinkedHashSet<>();
    private final Map<Integer, byte[]> customMapMarks = new java.util.LinkedHashMap<>();
    private int nextCustomMapMarkId = 1;
    private long lastTransformPersistNanos;
    private long nextTransformPersistAttemptNanos;
    private boolean transformDirty;
    private boolean closed;

    NativeGameSession(
            int conversationId,
            InetSocketAddress remote,
            DatagramChannel channel,
            ClientKeyEncryptor keyEncryptor,
            Function<String, Long> ticketConsumer,
            NativePlayerSnapshotService playerSnapshots,
            NativeGameStaticData staticData,
            NativeGachaService gachaService,
            NativeReconnectRegistry reconnectRegistry) {
        this.conversationId = conversationId;
        this.remote = remote;
        this.channel = channel;
        this.keyEncryptor = keyEncryptor;
        this.ticketConsumer = ticketConsumer;
        this.playerSnapshots = playerSnapshots;
        this.staticData = staticData;
        this.gachaService = gachaService;
        this.reconnectRegistry = reconnectRegistry;
        this.kcp = new Kcp(conversationId, this::writeDatagram);
        // Match zigrika's KCP defaults. The library used here otherwise limits
        // the receive window to 128 packets, which is too small for the login
        // and scene-initialisation burst sent by this client build.
        this.kcp.wndsize(32, 256);
    }

    int conversationId() {
        return conversationId;
    }

    InetSocketAddress remote() {
        return remote;
    }

    Long playerUid() {
        return playerUid;
    }

    boolean authenticated() {
        return authenticated;
    }

    void input(byte[] packet) throws IOException {
        ensureOpen();
        ByteBuf input = Unpooled.wrappedBuffer(packet);
        try {
            int result = kcp.input(input);
            if (result < 0) {
                throw new IOException("KCP input rejected packet: " + result);
            }
        } finally {
            input.release();
        }
        lastReceiveNanos = System.nanoTime();
        update();
        drainApplicationMessages();
    }

    void update() throws IOException {
        ensureOpen();
        kcp.update(elapsedMilliseconds());
        drainApplicationMessages();
    }

    boolean expired(long nowNanos) {
        long idleNanos = nowNanos - lastReceiveNanos;
        long timeoutNanos = authenticated
                ? java.time.Duration.ofMinutes(5).toNanos()
                : java.time.Duration.ofSeconds(10).toNanos();
        return idleNanos >= timeoutNanos || kcp.getState() < 0;
    }

    private void drainApplicationMessages() throws IOException {
        while (kcp.canRecv()) {
            int size = kcp.peekSize();
            if (size <= 0) {
                return;
            }
            ByteBuf output = Unpooled.buffer(size, size);
            try {
                int received = kcp.recv(output);
                if (received < 0) {
                    throw new IOException("KCP receive failed: " + received);
                }
                byte[] chunk = new byte[received];
                output.readBytes(chunk);
                accumulator.append(chunk);
            } finally {
                output.release();
            }

            byte[] body;
            while ((body = accumulator.poll()) != null) {
                dispatch(codec.decode(body, sessionKey));
            }
        }
    }

    private void dispatch(GameFrame request) throws IOException {
        if (request.messageId() == MOVE_PACKAGE_PUSH) {
            log.debug(
                    "GAME_UDP_MOVE uid={} conv={} payloadBytes={}",
                    playerUid,
                    Integer.toUnsignedString(conversationId),
                    request.payload().length);
        } else {
            log.info(
                    "GAME_UDP uid={} conv={} type={} msgId={} rpcId={} payloadBytes={}",
                    playerUid,
                    Integer.toUnsignedString(conversationId),
                    request.type(),
                    request.messageId(),
                    request.rpcId(),
                    request.payload().length);
        }

        if (request.type() == GameFrame.Type.PUSH) {
            switch (request.messageId()) {
                case MOVE_PACKAGE_PUSH -> handleMovePackage(request.payload());
                case TIME_STOP_PUSH -> handleTimeStop(request.payload());
                default -> log.debug(
                        "GAME_UDP_UNHANDLED_PUSH uid={} msgId={}",
                        playerUid,
                        request.messageId());
            }
            return;
        }
        if (request.type() != GameFrame.Type.REQUEST) {
            return;
        }
        switch (request.messageId()) {
            case PROTO_KEY_REQUEST -> handleProtoKey(request);
            case LOGIN_REQUEST -> handleLogin(request);
            case ENTER_GAME_REQUEST -> handleEnterGame(request);
            case RECONNECT_REQUEST -> handleReconnect(request);
            case ENTITY_ACTIVE_REQUEST -> handleEntityActive(request);
            case COMBAT_SEND_PACK_REQUEST -> handleCombatSendPack(request);
            case ENTER_AREA_REQUEST -> handleEnterArea(request);
            case BUTTON_STATE_REQUEST -> handleButtonState(request);
            case ENTITY_POSITION_REQUEST -> respond(
                    request.rpcId(),
                    ENTITY_POSITION_RESPONSE,
                    ProtoWire.writer()
                            .message(3, vector(
                                    playerSnapshot == null ? 0 : playerSnapshot.x(),
                                    playerSnapshot == null ? 0 : playerSnapshot.y(),
                                    playerSnapshot == null ? 0 : playerSnapshot.z()))
                            .toByteArray());
            case UPDATE_VOXEL_ENV_REQUEST -> respond(
                    request.rpcId(),
                    UPDATE_VOXEL_ENV_RESPONSE,
                    ProtoWire.writer()
                            .integer(15, ProtoWire.integer(request.payload(), 13))
                            .toByteArray());
            case ADVENTURE_MANUAL_REQUEST -> respond(
                    request.rpcId(),
                    ADVENTURE_MANUAL_RESPONSE,
                    ProtoWire.writer().message(13, new byte[0]).toByteArray());
            case ADVENTURE_MANUAL_DATA_REQUEST -> respond(
                    request.rpcId(),
                    ADVENTURE_MANUAL_DATA_RESPONSE,
                    ProtoWire.writer().message(1, new byte[0]).toByteArray());
            case WEEKLY_FRAMEWORK_INFO_REQUEST -> handleWeeklyFrameworkInfo(request);
            case TOWER_REQUEST -> respond(
                    request.rpcId(),
                    TOWER_RESPONSE,
                    ProtoWire.writer().message(10, new byte[0]).toByteArray());
            case TELEPORT_DATA_REQUEST -> handleTeleportData(request);
            case TELEPORT_TRANSFER_REQUEST -> handleTeleportTransfer(request);
            case NORMAL_ITEM_REQUEST -> handleNormalItems(request);
            case WEAPON_ITEM_REQUEST -> handleWeaponItems(request);
            case PHANTOM_ITEM_REQUEST -> handlePhantomItems(request);
            case GET_FORMATION_DATA_REQUEST -> handleFormationData(request);
            case UPDATE_FORMATION_REQUEST -> handleUpdateFormation(request);
            case ENERGY_SYNC_REQUEST -> handleEnergySync(request);
            case TIME_CHECK_REQUEST -> handleTimeCheck(request);
            case PRIVATE_CHAT_DATA_REQUEST -> handlePrivateChatData(request);
            case PRIVATE_CHAT_HISTORY_REQUEST -> handlePrivateChatHistory(request);
            case PRIVATE_CHAT_REQUEST -> handlePrivateChat(request);
            case TUTORIAL_UNLOCK_REQUEST -> handleTutorialUnlock(request);
            case PAY_INFO_REQUEST -> respond(
                    request.rpcId(),
                    PAY_INFO_RESPONSE,
                    ProtoWire.writer()
                            .integer(12, ProtoWire.integer(request.payload(), 10))
                            .toByteArray());
            case PAY_SHOP_INFO_REQUEST -> respond(
                    request.rpcId(),
                    PAY_SHOP_INFO_RESPONSE,
                    ProtoWire.writer()
                            .integer(2, ProtoWire.integer(request.payload(), 5))
                            .toByteArray());
            case ACTIVITY_REQUEST -> respond(
                    request.rpcId(), ACTIVITY_RESPONSE, new byte[0]);
            case ALL_MSG_REQUEST -> handleQuestSnapshotRequest(request, ALL_MSG_RESPONSE);
            case QUEST_REVIEW_DATA_REQUEST -> handleQuestSnapshotRequest(
                    request, QUEST_REVIEW_DATA_RESPONSE);
            case ENTITY_ON_LANDED_REQUEST -> respond(
                    request.rpcId(), ENTITY_ON_LANDED_RESPONSE, new byte[0]);
            case MAP_UNLOCK_FIELD_INFO_REQUEST -> handleMapUnlockFieldInfo(request);
            case MAP_TRACE_INFO_REQUEST -> handleMapTraceInfo(request);
            case MAP_TRACE_REQUEST -> handleMapTrace(request);
            case MAP_CANCEL_TRACE_REQUEST -> handleMapCancelTrace(request);
            case MAP_MARK_REQUEST -> handleMapMark(request);
            case REMOVE_MAP_MARK_REQUEST -> handleRemoveMapMark(request);
            case EXPLORE_PROGRESS_REQUEST -> handleExploreProgress(request);
            case COUNTRY_EXPLORE_SCORE_INFO_REQUEST -> handleCountryExploreScore(request);
            case MULTI_EXPLORE_SCORE_REWARD_REQUEST -> respond(
                    request.rpcId(), MULTI_EXPLORE_SCORE_REWARD_RESPONSE, new byte[0]);
            case RECEIVE_AREA_STAGE_REWARD_REQUEST -> handleReceiveAreaStageReward(request);
            case TOWER_SEASON_UPDATE_REQUEST -> handleTowerSeasonUpdate(request);
            case DARK_COAST_DELIVERY_REQUEST -> handleDarkCoastDelivery(request);
            case INFR_V2_INFO_REQUEST -> handleInfrV2Info(request);
            case FORGE_INFO_REQUEST -> handleForgeInfo(request);
            case GACHA_INFO_REQUEST -> handleGachaInfo(request);
            case GACHA_REQUEST -> handleGacha(request);
            case GACHA_USE_POOL_REQUEST -> handleGachaUsePool(request);
            case GACHA_POOL_DETAIL_REQUEST -> handleGachaPoolDetail(request);
            default -> {
                Integer responseId = RequestResponseTable.responseId(request.messageId());
                if (responseId != null) {
                    respond(request.rpcId(), responseId, new byte[0]);
                    log.debug(
                            "GAME_UDP_EMPTY_RESPONSE uid={} requestId={} responseId={}",
                            playerUid,
                            request.messageId(),
                            responseId);
                } else {
                    log.warn(
                            "GAME_UDP_UNIMPLEMENTED uid={} conv={} msgId={} rpcId={}",
                            playerUid,
                            Integer.toUnsignedString(conversationId),
                            request.messageId(),
                            request.rpcId());
                }
            }
        }
    }

    private void handleProtoKey(GameFrame request) throws IOException {
        if (sessionKey != null) {
            throw new IOException("The protocol key was already negotiated");
        }
        byte[] nextKey = new byte[32];
        RANDOM.nextBytes(nextKey);
        byte[] response = ProtoWire.writer()
                .integer(2, 2)
                .bytes(3, keyEncryptor.encrypt(nextKey))
                .toByteArray();
        respond(request.rpcId(), PROTO_KEY_RESPONSE, response);
        sessionKey = nextKey;
    }

    private void handleLogin(GameFrame request) throws IOException {
        if (sessionKey == null) {
            throw new IOException("Login arrived before protocol-key negotiation");
        }
        String ticket = ProtoWire.string(request.payload(), 4);
        try {
            playerUid = ticketConsumer.apply(ticket);
        } catch (RuntimeException exception) {
            throw new IOException("Invalid or expired game login ticket", exception);
        }

        String reconnectToken = reconnectRegistry.issue(playerUid);
        byte[] response = ProtoWire.writer()
                .string(2, reconnectToken)
                .integer(3, Instant.now().toEpochMilli())
                .toByteArray();
        respond(request.rpcId(), LOGIN_RESPONSE, response);
        log.info("GAME_UDP_LOGIN accepted uid={} conv={}", playerUid, Integer.toUnsignedString(conversationId));
    }

    private void handleEnterGame(GameFrame request) throws IOException {
        if (playerUid == null) {
            throw new IOException("EnterGame arrived before Login");
        }
        respond(request.rpcId(), ENTER_GAME_RESPONSE, new byte[0]);
        authenticated = true;

        NativePlayerSnapshotService.PlayerSnapshot snapshot = playerSnapshots.load(playerUid);
        sendInitialData(snapshot);
        log.info("GAME_UDP_ENTER authenticated uid={} conv={}", playerUid, Integer.toUnsignedString(conversationId));
    }

    private void handleReconnect(GameFrame request) throws IOException {
        if (sessionKey == null) {
            throw new IOException("Reconnect arrived before protocol-key negotiation");
        }
        long requestedUid = ProtoWire.integer(request.payload(), 1);
        long lastServerSequence = ProtoWire.integer(request.payload(), 2);
        String reconnectToken = ProtoWire.string(request.payload(), 3);
        if (requestedUid <= 0) {
            throw new IOException("Reconnect did not contain a valid player UID");
        }
        if (!reconnectRegistry.validate(requestedUid, reconnectToken)) {
            throw new IOException("Reconnect token is invalid or expired");
        }

        NativePlayerSnapshotService.PlayerSnapshot snapshot = playerSnapshots.load(requestedUid);
        playerUid = snapshot.uid();
        authenticated = true;
        byte[] response = ProtoWire.writer()
                .integer(2, lastServerSequence)
                .integer(3, Instant.now().toEpochMilli())
                .toByteArray();
        respond(request.rpcId(), RECONNECT_RESPONSE, response);
        sendInitialData(snapshot);
        log.info("GAME_UDP_RECONNECT accepted uid={} conv={}", playerUid, Integer.toUnsignedString(conversationId));
    }

    private void sendInitialData(NativePlayerSnapshotService.PlayerSnapshot snapshot) throws IOException {
        playerSnapshot = snapshot;
        trackedMapMarks.clear();
        trackedMapMarks.addAll(snapshot.trackedMarks());
        customMapMarks.clear();
        for (NativePlayerSnapshotService.MapMark mark : snapshot.mapMarks()) {
            customMapMarks.put(mark.markId(), mapMarkBytes(mark));
            nextCustomMapMarkId = Math.max(nextCustomMapMarkId, mark.markId() + 1);
        }
        push(BASIC_INFO_NOTIFY, basicInfo(snapshot));
        push(ROLE_CONFIG_INFO_NOTIFY, roleConfigInfo(snapshot));
        push(FUNC_OPEN_NOTIFY, functionOpenInfo());
        push(ITEM_PKG_OPEN_NOTIFY, openItemPackages());
        push(ENERGY_UPDATE_NOTIFY, energyInfo());
        push(NORMAL_ITEM_UPDATE_NOTIFY, normalItems(snapshot, 4, true));
        push(ROLE_CHANGE_UNLOCK_NOTIFY, roleChangeUnlock(snapshot));
        // IsLogin differentiates the initial cosmetic snapshot from a live
        // skin-unlock event. An empty payload defaults this to false and makes
        // the client display a spurious unlock popup during scene loading.
        push(UNLOCK_SKIN_DATA_NOTIFY, ProtoWire.writer().bool(2, true).toByteArray());
        for (int messageId : EMPTY_INITIAL_PUSHES) {
            push(messageId, new byte[0]);
        }
        push(ROLE_LIST_NOTIFY, roleList(snapshot));
        push(PUSH_CONTEXT_ID_NOTIFY, new byte[0]);
        push(PUSH_DATA_COMPLETE_NOTIFY, new byte[0]);
        push(EXPLORE_TOOL_ALL_NOTIFY, ProtoWire.writer().integer(15, 1001).toByteArray());
        push(VISION_EXPLORE_SKILL_NOTIFY, ProtoWire.writer().integer(3, 1001).toByteArray());
        push(JOIN_SCENE_NOTIFY, joinScene(snapshot));
        push(AFTER_JOIN_SCENE_NOTIFY, new byte[0]);
        push(SWITCH_BATTLE_MODE_NOTIFY, new byte[0]);
        push(INFRASTRUCTURE_ROAD_NOTIFY, ProtoWire.writer().message(7, new byte[0]).toByteArray());
        push(TIME_CHECK_NOTIFY, timeCheck());
        push(UPDATE_FORMATION_NOTIFY, updateFormation(snapshot));
        push(FORMATION_ATTR_NOTIFY, formationAttributes());
    }

    private void handleQuestSnapshotRequest(GameFrame request, int responseId) throws IOException {
        pushQuestSnapshot();
        respond(request.rpcId(), responseId, new byte[0]);
    }

    private void pushQuestSnapshot() throws IOException {
        if (playerUid == null) {
            return;
        }

        List<NativePlayerSnapshotService.QuestSnapshot> quests = playerSnapshots.loadQuests(playerUid);
        ProtoWire.Writer questList = ProtoWire.writer();
        for (NativePlayerSnapshotService.QuestSnapshot quest : quests) {
            questList.message(6, ProtoWire.writer()
                    .integer(1, quest.questId())
                    .integer(2, quest.protocolStatus())
                    .toByteArray());
        }
        push(QUEST_LIST_NOTIFY, questList.toByteArray());

        NativePlayerSnapshotService.QuestSnapshot activeQuest = quests.stream()
                .filter(NativePlayerSnapshotService.QuestSnapshot::active)
                .findFirst()
                .orElse(null);
        if (activeQuest != null) {
            pushActiveQuestTree(activeQuest);
            // zigrika tracks its single active opening quest by default.
            push(TRACE_QUEST_NOTIFY, ProtoWire.writer()
                    .integer(11, activeQuest.questId())
                    .toByteArray());
            return;
        }

        push(TRACE_QUEST_NOTIFY, new byte[0]);
        for (NativePlayerSnapshotService.QuestSnapshot quest : quests) {
            if (!quest.completed()) {
                continue;
            }
            push(BEHAVIOR_TREE_DELETE_NOTIFY, ProtoWire.writer()
                    .integer(7, quest.questId())
                    .toByteArray());
            push(QUEST_FINISH_LIST_NOTIFY, ProtoWire.writer()
                    .integer(12, quest.questId())
                    .toByteArray());
        }
    }

    private void pushActiveQuestTree(NativePlayerSnapshotService.QuestSnapshot quest) throws IOException {
        long activeNodeId = quest.currentNodeId() <= 1 ? 4 : quest.currentNodeId();
        long parentNodeId = switch ((int) activeNodeId) {
            case 4 -> 23;
            case 5 -> 77;
            case 6 -> 114;
            default -> 1;
        };

        ProtoWire.Writer tree = ProtoWire.writer()
                .integer(1, playerUid)
                .integer(2, quest.questId())
                .integer(3, 1)
                .integer(4, quest.questId())
                .message(5, questTreeNode(1, false));
        if (parentNodeId != 1) {
            tree.message(5, questTreeNode(parentNodeId, false));
        }
        tree.message(5, questTreeNode(activeNodeId, true));

        push(BEHAVIOR_TREE_INFO_NOTIFY, ProtoWire.writer()
                .message(9, tree.toByteArray())
                .toByteArray());
        push(UPDATE_CHILD_QUEST_NODE_STATUS_NOTIFY, ProtoWire.writer()
                .integer(15, playerUid)
                .integer(7, quest.questId())
                .integer(3, activeNodeId)
                .integer(10, 3)
                .toByteArray());
    }

    private static byte[] questTreeNode(long nodeId, boolean childQuestNode) {
        ProtoWire.Writer node = ProtoWire.writer().integer(1, 2);
        if (childQuestNode) {
            node.message(2, ProtoWire.writer().integer(1, 3).toByteArray());
        }
        return ProtoWire.writer()
                .integer(1, nodeId)
                .message(2, node.toByteArray())
                .toByteArray();
    }

    private static byte[] roleConfigInfo(NativePlayerSnapshotService.PlayerSnapshot snapshot) {
        ProtoWire.Writer notify = ProtoWire.writer();
        for (NativePlayerSnapshotService.FightRole role : snapshot.roles()) {
            notify.message(7, ProtoWire.writer()
                    .integer(1, role.roleId())
                    .integer(2, role.skillBranch())
                    .toByteArray());
        }
        return notify.toByteArray();
    }

    private byte[] functionOpenInfo() {
        ProtoWire.Writer notify = ProtoWire.writer();
        for (int functionId : staticData.functionIds()) {
            notify.message(14, ProtoWire.writer()
                    .integer(1, functionId)
                    .integer(5, 2)
                    .toByteArray());
        }
        return notify.toByteArray();
    }

    private static byte[] openItemPackages() {
        ProtoWire.Writer notify = ProtoWire.writer();
        for (int packageId = 0; packageId < 8; packageId++) {
            notify.integerPresent(10, packageId);
        }
        return notify.toByteArray();
    }

    private static byte[] energyInfo() {
        return ProtoWire.writer()
                .message(11, ProtoWire.writer()
                        .integer(1, 240)
                        .integer(3, 5)
                        .toByteArray())
                .message(11, ProtoWire.writer()
                        .integer(1, 480)
                        .integer(3, 6)
                        .toByteArray())
                .toByteArray();
    }

    private static byte[] normalItems(
            NativePlayerSnapshotService.PlayerSnapshot snapshot,
            int listField,
            boolean includeNoTips) {
        ProtoWire.Writer message = ProtoWire.writer();
        for (NativePlayerSnapshotService.ItemStack item : snapshot.items()) {
            message.message(listField, ProtoWire.writer()
                    .integer(1, item.itemId())
                    .integer(2, Math.min(item.quantity(), Integer.MAX_VALUE))
                    .toByteArray());
        }
        if (includeNoTips) {
            message.bool(11, true);
        }
        return message.toByteArray();
    }

    private byte[] roleChangeUnlock(NativePlayerSnapshotService.PlayerSnapshot snapshot) {
        ProtoWire.Writer notify = ProtoWire.writer();
        for (int roleId : staticData.mainRolesForGender(snapshot.gender())) {
            notify.integer(10, roleId);
        }
        return notify.toByteArray();
    }

    private void handleEntityActive(GameFrame request) throws IOException {
        if (!authenticated || playerSnapshot == null) {
            throw new IOException("EntityActive arrived before EnterGame");
        }

        long entityId = ProtoWire.integer(request.payload(), 4);
        byte[] response = entityActiveResponse(playerSnapshot, entityId);
        respond(request.rpcId(), ENTITY_ACTIVE_RESPONSE, response);
        log.info("GAME_UDP_ENTITY_ACTIVE uid={} entityId={}", playerUid, entityId);
    }

    private void handleEnterArea(GameFrame request) throws IOException {
        long areaId = ProtoWire.integer(request.payload(), 9);
        respond(
                request.rpcId(),
                ENTER_AREA_RESPONSE,
                ProtoWire.writer().integer(14, areaId).toByteArray());
    }

    private void handleButtonState(GameFrame request) throws IOException {
        long type = ProtoWire.integer(request.payload(), 8);
        if (type == 0) {
            type = ProtoWire.integer(request.payload(), 3);
        }
        byte[] result = ProtoWire.writer()
                .integer(2, type)
                .bool(3, true)
                .toByteArray();
        byte[] response = ProtoWire.writer()
                .message(1, result)
                .integer(4, type)
                .bool(12, true)
                .toByteArray();
        respond(request.rpcId(), BUTTON_STATE_RESPONSE, response);
    }

    private void handleTeleportData(GameFrame request) throws IOException {
        ProtoWire.Writer response = ProtoWire.writer();
        // The original Zig service exposes every configured teleporter here.
        // The client uses this list to make both small and central beacons
        // interactable; database progress is still recorded when one is used.
        for (int teleporterId : staticData.teleporterIds()) {
            response.integer(7, teleporterId);
        }
        respond(request.rpcId(), TELEPORT_DATA_RESPONSE, response.toByteArray());
    }

    private void handleTeleportTransfer(GameFrame request) throws IOException {
        if (!authenticated || playerSnapshot == null || playerUid == null) {
            throw new IOException("TeleportTransfer arrived before EnterGame");
        }
        int teleporterId = Math.toIntExact(ProtoWire.integer(request.payload(), 4));
        NativeGameStaticData.TeleportTarget target = staticData.teleportTarget(teleporterId);
        if (target == null) {
            respond(
                    request.rpcId(),
                    TELEPORT_TRANSFER_RESPONSE,
                    ProtoWire.writer().integer(2, 300060).toByteArray());
            return;
        }

        playerSnapshots.unlockTeleporter(playerUid, teleporterId);

        if (playerSnapshot.instanceId() == target.mapId()) {
            playerSnapshot = playerSnapshots.persistTransform(playerSnapshot.withTransform(
                    target.x(),
                    target.y(),
                    target.z(),
                    playerSnapshot.pitch(),
                    playerSnapshot.yaw(),
                    playerSnapshot.roll()));
            markTransformPersisted();
            push(
                    TELEPORT_NOTIFY,
                    ProtoWire.writer()
                            .integer(8, target.mapId())
                            .message(1, vector(target.x(), target.y(), target.z()))
                            .toByteArray());
        } else {
            push(
                    LEAVE_SCENE_NOTIFY,
                    ProtoWire.writer()
                            .integer(5, playerUid)
                            .string(1, "")
                            .message(13, new byte[0])
                            .toByteArray());
            playerSnapshot = playerSnapshots.persistTeleport(playerSnapshot.withTeleport(
                    target.mapId(), target.x(), target.y(), target.z()));
            markTransformPersisted();
            push(EXPLORE_TOOL_ALL_NOTIFY, ProtoWire.writer().integer(15, 1001).toByteArray());
            push(VISION_EXPLORE_SKILL_NOTIFY, ProtoWire.writer().integer(3, 1001).toByteArray());
            push(JOIN_SCENE_NOTIFY, joinScene(playerSnapshot));
            push(AFTER_JOIN_SCENE_NOTIFY, new byte[0]);
            push(SWITCH_BATTLE_MODE_NOTIFY, new byte[0]);
            push(INFRASTRUCTURE_ROAD_NOTIFY, ProtoWire.writer().message(7, new byte[0]).toByteArray());
            push(TIME_CHECK_NOTIFY, timeCheck());
            push(UPDATE_FORMATION_NOTIFY, updateFormation(playerSnapshot));
            push(FORMATION_ATTR_NOTIFY, formationAttributes());
        }

        respond(
                request.rpcId(),
                TELEPORT_TRANSFER_RESPONSE,
                ProtoWire.writer()
                        .integer(13, target.mapId())
                        .float32(12, target.x())
                        .float32(3, target.y())
                        .float32(14, target.z())
                        .toByteArray());
    }

    private void markTransformPersisted() {
        transformDirty = false;
        lastTransformPersistNanos = System.nanoTime();
        nextTransformPersistAttemptNanos = 0;
    }

    private void handleNormalItems(GameFrame request) throws IOException {
        byte[] response = playerSnapshot == null
                ? new byte[0]
                : normalItems(playerSnapshot, 3, false);
        respond(request.rpcId(), NORMAL_ITEM_RESPONSE, response);
    }

    private void handleWeaponItems(GameFrame request) throws IOException {
        ProtoWire.Writer response = ProtoWire.writer();
        if (playerSnapshot != null) {
            for (NativePlayerSnapshotService.Weapon weapon : playerSnapshot.weapons()) {
                response.message(6, ProtoWire.writer()
                        .integer(1, weapon.itemId())
                        .integer(2, weapon.weaponUid())
                        .integer(3, weapon.functionValue())
                        .integer(4, weapon.level())
                        .integer(5, weapon.experience())
                        .integer(6, weapon.breach())
                        .integer(7, weapon.resonanceLevel())
                        .integer(8, weapon.equippedRoleId())
                        .toByteArray());
            }
        }
        respond(request.rpcId(), WEAPON_ITEM_RESPONSE, response.toByteArray());
    }

    private void handlePhantomItems(GameFrame request) throws IOException {
        ProtoWire.Writer response = ProtoWire.writer();
        if (playerSnapshot != null) {
            for (NativePlayerSnapshotService.Echo echo : playerSnapshot.echoes()) {
                ProtoWire.Writer item = ProtoWire.writer()
                        .integer(1, echo.itemId())
                        .integer(2, echo.echoUid())
                        .integer(3, echo.functionValue())
                        .integer(4, echo.level())
                        .integer(5, echo.experience())
                        .integer(8, echo.fetterGroupId())
                        .integer(9, echo.skinId())
                        .integer(12, 1);
                for (NativePlayerSnapshotService.EchoProperty property : echo.properties()) {
                    int field = switch (property.kind()) {
                        case "MAIN" -> 6;
                        case "SUB" -> 7;
                        case "UNACK" -> 10;
                        default -> 0;
                    };
                    if (field != 0) {
                        item.message(field, ProtoWire.writer()
                                .integer(1, property.propertyId())
                                .integer(2, property.value())
                                .toByteArray());
                    }
                }
                response.message(3, item.toByteArray());
            }
            for (NativePlayerSnapshotService.FightRole role : playerSnapshot.roles()) {
                int mainEchoUid = playerSnapshot.echoes().stream()
                        .filter(echo -> echo.equippedRoleId() == role.roleId() && echo.equippedSlot() == 0)
                        .mapToInt(NativePlayerSnapshotService.Echo::echoUid)
                        .findFirst()
                        .orElse(0);
                response.message(8, ProtoWire.writer()
                        .integer(1, role.roleId())
                        .integer(2, mainEchoUid)
                        .toByteArray());
            }
        }
        response.integer(2, staticData.maxCalabashCost());
        respond(request.rpcId(), PHANTOM_ITEM_RESPONSE, response.toByteArray());
    }

    private void handleFormationData(GameFrame request) throws IOException {
        byte[] response = playerSnapshot == null
                ? new byte[0]
                : ProtoWire.writer().message(10, fightFormation(playerSnapshot)).toByteArray();
        respond(request.rpcId(), GET_FORMATION_DATA_RESPONSE, response);
    }

    private void handleWeeklyFrameworkInfo(GameFrame request) throws IOException {
        long beginTime = Instant.now().toEpochMilli();
        ProtoWire.Writer framework = ProtoWire.writer()
                .integer(1, 1)
                .integer(3, beginTime)
                .integer(4, beginTime + 604_800_000L)
                .integer(7, 1);
        for (int score = 1_000; score <= 6_000; score += 1_000) {
            framework.integer(5, score);
        }
        respond(
                request.rpcId(),
                WEEKLY_FRAMEWORK_INFO_RESPONSE,
                ProtoWire.writer().message(5, framework.toByteArray()).toByteArray());
    }

    private void handleUpdateFormation(GameFrame request) throws IOException {
        if (playerUid == null || playerSnapshot == null) {
            respond(
                    request.rpcId(),
                    UPDATE_FORMATION_RESPONSE,
                    ProtoWire.writer().integer(1, ERR_FORMATION_UNKNOWN).toByteArray());
            return;
        }

        List<AssetTransactionService.FormationChange> changes = new ArrayList<>();
        try {
            for (byte[] formation : ProtoWire.messages(request.payload(), 12)) {
                int formationId = Math.toIntExact(ProtoWire.integer(formation, 1));
                List<Integer> roleIds = ProtoWire.integers(formation, 3).stream()
                        .map(Math::toIntExact)
                        .toList();
                int currentRoleId = Math.toIntExact(ProtoWire.integer(formation, 2));
                if (roleIds.isEmpty()) {
                    currentRoleId = 0;
                } else if (!roleIds.contains(currentRoleId)) {
                    currentRoleId = roleIds.getFirst();
                }
                changes.add(new AssetTransactionService.FormationChange(
                        formationId - 1,
                        ProtoWire.string(formation, 5),
                        currentRoleId,
                        ProtoWire.integer(formation, 4) != 0,
                        roleIds));
            }
        } catch (RuntimeException exception) {
            log.warn("GAME_UDP_FORMATION_MALFORMED uid={}", playerUid, exception);
            respond(
                    request.rpcId(),
                    UPDATE_FORMATION_RESPONSE,
                    ProtoWire.writer().integer(1, ERR_FORMATION_UNKNOWN).toByteArray());
            return;
        }

        NativePlayerSnapshotService.PlayerSnapshot previous = playerSnapshot;
        try {
            playerSnapshots.updateFormations(playerUid, changes);
            playerSnapshot = playerSnapshots.load(playerUid);
            pushFormationEntityChanges(previous, playerSnapshot);
            push(UPDATE_GROUP_FORMATION_NOTIFY, groupFormation(playerSnapshot));
            push(UPDATE_FORMATION_NOTIFY, updateFormation(playerSnapshot));
            respond(request.rpcId(), UPDATE_FORMATION_RESPONSE, new byte[0]);
        } catch (AssetException exception) {
            log.warn(
                    "GAME_UDP_FORMATION_REJECTED uid={} code={} message={}",
                    playerUid,
                    exception.code(),
                    exception.getMessage());
            respond(
                    request.rpcId(),
                    UPDATE_FORMATION_RESPONSE,
                    ProtoWire.writer().integer(1, ERR_FORMATION_UNKNOWN).toByteArray());
        }
    }

    private void pushFormationEntityChanges(
            NativePlayerSnapshotService.PlayerSnapshot previous,
            NativePlayerSnapshotService.PlayerSnapshot current) throws IOException {
        Set<Long> previousEntities = new LinkedHashSet<>();
        for (NativePlayerSnapshotService.FightRole role : previous.roles()) {
            if (role.entityId() > 0) {
                previousEntities.add(role.entityId());
            }
        }

        Set<Long> currentEntities = new LinkedHashSet<>();
        for (NativePlayerSnapshotService.FightRole role : current.roles()) {
            if (role.entityId() > 0) {
                currentEntities.add(role.entityId());
            }
        }

        ProtoWire.Writer removed = ProtoWire.writer().bool(4, true);
        int removedCount = 0;
        for (long entityId : previousEntities) {
            if (!currentEntities.contains(entityId)) {
                removed.message(5, ProtoWire.writer().integer(1, entityId).toByteArray());
                removedCount++;
            }
        }
        if (removedCount != 0) {
            push(ENTITY_REMOVE_NOTIFY, removed.toByteArray());
        }

        ProtoWire.Writer added = ProtoWire.writer();
        int addedCount = 0;
        for (NativePlayerSnapshotService.FightRole role : current.roles()) {
            if (role.entityId() > 0 && !previousEntities.contains(role.entityId())) {
                added.message(6, roleEntity(current, role));
                addedCount++;
            }
        }
        if (addedCount != 0) {
            push(ENTITY_ADD_NOTIFY, added.toByteArray());
        }
    }

    private static byte[] groupFormation(NativePlayerSnapshotService.PlayerSnapshot snapshot) {
        ProtoWire.Writer fightRoles = ProtoWire.writer()
                .integer(1, 1)
                .integer(3, snapshot.currentRole());
        for (NativePlayerSnapshotService.FightRole role : snapshot.roles()) {
            if (role.entityId() <= 0) {
                continue;
            }
            fightRoles.message(2, ProtoWire.writer()
                    .integer(1, role.roleId())
                    .integer(2, role.entityId())
                    .bool(3, role.onStageWithoutControl())
                    .toByteArray());
        }
        byte[] group = ProtoWire.writer()
                .integer(1, snapshot.uid())
                .message(2, fightRoles.toByteArray())
                .integer(3, 1)
                .toByteArray();
        return ProtoWire.writer().message(2, group).toByteArray();
    }

    private void handleEnergySync(GameFrame request) throws IOException {
        ProtoWire.Writer response = ProtoWire.writer();
        for (long energyType : ProtoWire.integers(request.payload(), 10)) {
            long count = energyType == 5 ? 240 : energyType == 6 ? 480 : 0;
            response.message(5, ProtoWire.writer()
                    .integer(1, count)
                    .integer(3, energyType)
                    .toByteArray());
        }
        respond(request.rpcId(), ENERGY_SYNC_RESPONSE, response.toByteArray());
    }

    private void handleTimeCheck(GameFrame request) throws IOException {
        long now = Instant.now().toEpochMilli();
        long clientTime = ProtoWire.integer(request.payload(), 4);
        byte[] response = ProtoWire.writer()
                .integer(2, clientTime)
                .integer(10, now)
                .integer(11, now)
                .integer(7, now)
                .integer(1, currentFlowTimestamp())
                .toByteArray();
        respond(request.rpcId(), TIME_CHECK_RESPONSE, response);
    }

    private void handlePrivateChatData(GameFrame request) throws IOException {
        byte[] history = ProtoWire.writer()
                .integer(1, CHAT_BOT_UID)
                .message(2, chatBotGreeting())
                .integer(4, 1)
                .toByteArray();
        push(
                PRIVATE_CHAT_HISTORY_NOTIFY,
                ProtoWire.writer().message(11, history).toByteArray());
        respond(
                request.rpcId(),
                PRIVATE_CHAT_DATA_RESPONSE,
                ProtoWire.writer().bool(12, true).toByteArray());
    }

    private void handlePrivateChatHistory(GameFrame request) throws IOException {
        if (ProtoWire.integer(request.payload(), 9) == CHAT_BOT_UID) {
            push(
                    PRIVATE_MESSAGE_NOTIFY,
                    ProtoWire.writer().message(2, chatBotGreeting()).toByteArray());
        }
        respond(request.rpcId(), PRIVATE_CHAT_HISTORY_RESPONSE, new byte[0]);
    }

    private void handlePrivateChat(GameFrame request) throws IOException {
        respond(
                request.rpcId(),
                PRIVATE_CHAT_RESPONSE,
                ProtoWire.writer()
                        .integer(7, ProtoWire.integer(request.payload(), 8))
                        .string(1, ProtoWire.string(request.payload(), 15))
                        .toByteArray());
    }

    private static byte[] chatBotGreeting() {
        return ProtoWire.writer()
                .integer(1, CHAT_BOT_UID)
                .string(3, CHAT_BOT_GREETING)
                .toByteArray();
    }

    private void handleTutorialUnlock(GameFrame request) throws IOException {
        long tutorialId = ProtoWire.integer(request.payload(), 6);
        byte[] unlockInfo = ProtoWire.writer()
                .integer(1, tutorialId)
                .integer(2, Instant.now().getEpochSecond())
                .toByteArray();
        respond(
                request.rpcId(),
                TUTORIAL_UNLOCK_RESPONSE,
                ProtoWire.writer().message(11, unlockInfo).toByteArray());
    }

    private void handleMovePackage(byte[] payload) {
        if (!authenticated || playerSnapshot == null || playerUid == null) {
            return;
        }
        for (byte[] movingEntity : ProtoWire.messages(payload, 12)) {
            long entityId = ProtoWire.integer(movingEntity, 1);
            boolean controlledRole = playerSnapshot.roles().stream()
                    .anyMatch(role -> role.roleId() == playerSnapshot.currentRole()
                            && role.entityId() == entityId);
            if (!controlledRole) {
                continue;
            }
            List<byte[]> samples = ProtoWire.messages(movingEntity, 3);
            if (samples.isEmpty()) {
                continue;
            }
            byte[] lastSample = samples.getLast();
            byte[] location = ProtoWire.bytes(lastSample, 2);
            if (location.length == 0) {
                continue;
            }
            byte[] rotation = ProtoWire.bytes(lastSample, 3);
            double x = ProtoWire.float32(location, 1);
            double y = ProtoWire.float32(location, 2);
            double z = ProtoWire.float32(location, 3);
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                    || (x == 0.0 && y == 0.0 && z == 0.0)) {
                continue;
            }
            double rotationX = rotation.length == 0 ? playerSnapshot.pitch() : ProtoWire.float32(rotation, 1);
            double rotationY = rotation.length == 0 ? playerSnapshot.yaw() : ProtoWire.float32(rotation, 2);
            double rotationZ = rotation.length == 0 ? playerSnapshot.roll() : ProtoWire.float32(rotation, 3);
            playerSnapshot = playerSnapshot.withTransform(
                    x,
                    y,
                    z,
                    rotationX,
                    rotationY,
                    rotationZ);
            transformDirty = true;
        }
        persistTransformIfDue(false);
    }

    private void handleTimeStop(byte[] payload) {
        setTimeDilation(ProtoWire.float32(payload, 15));
    }

    private void handleMapUnlockFieldInfo(GameFrame request) throws IOException {
        ProtoWire.Writer unlock = ProtoWire.writer();
        for (int id : staticData.multiMapIds()) {
            unlock.integer(2, id);
        }
        for (int id : staticData.mapBlockIds()) {
            unlock.integer(15, id);
        }
        push(MAP_UNLOCK_DATA_NOTIFY, unlock.toByteArray());

        ProtoWire.Writer response = ProtoWire.writer();
        for (int id : staticData.fogIds()) {
            response.integer(14, id);
        }
        respond(request.rpcId(), MAP_UNLOCK_FIELD_INFO_RESPONSE, response.toByteArray());
    }

    private void handleMapTrace(GameFrame request) throws IOException {
        int markId = Math.toIntExact(ProtoWire.integer(request.payload(), 9));
        if (markId > 0) {
            trackedMapMarks.add(markId);
            if (playerUid != null) {
                playerSnapshots.trackMapMark(playerUid, markId);
            }
        }
        respond(
                request.rpcId(),
                MAP_TRACE_RESPONSE,
                ProtoWire.writer().integer(14, markId).toByteArray());
    }

    private void handleMapTraceInfo(GameFrame request) throws IOException {
        if (!customMapMarks.isEmpty()) {
            ProtoWire.Writer marks = ProtoWire.writer();
            customMapMarks.values().forEach(mark -> marks.message(13, mark));
            push(MAP_MARK_INFO_NOTIFY, marks.toByteArray());
        }
        ProtoWire.Writer response = ProtoWire.writer();
        for (int markId : trackedMapMarks) {
            response.integer(12, markId);
        }
        respond(request.rpcId(), MAP_TRACE_INFO_RESPONSE, response.toByteArray());
    }

    private void handleMapCancelTrace(GameFrame request) throws IOException {
        int markId = Math.toIntExact(ProtoWire.integer(request.payload(), 14));
        trackedMapMarks.remove(markId);
        if (playerUid != null) {
            playerSnapshots.untrackMapMark(playerUid, markId);
        }
        respond(
                request.rpcId(),
                MAP_CANCEL_TRACE_RESPONSE,
                ProtoWire.writer().integer(6, markId).toByteArray());
    }

    private void handleMapMark(GameFrame request) throws IOException {
        byte[] requested = ProtoWire.bytes(request.payload(), 10);
        if (requested.length == 0) {
            respond(request.rpcId(), MAP_MARK_RESPONSE, new byte[0]);
            return;
        }
        int markId = nextCustomMapMarkId++;
        NativePlayerSnapshotService.MapMark savedMark = new NativePlayerSnapshotService.MapMark(
                markId,
                Math.toIntExact(ProtoWire.integer(requested, 8)),
                Math.toIntExact(ProtoWire.integer(requested, 5)),
                Math.toIntExact(ProtoWire.integer(requested, 4)),
                ProtoWire.float32(requested, 1),
                ProtoWire.float32(requested, 2),
                ProtoWire.float32(requested, 3),
                Math.toIntExact(ProtoWire.integer(requested, 7)),
                false,
                0);
        byte[] mark = mapMarkBytes(savedMark);
        customMapMarks.put(markId, mark);
        if (playerUid != null) {
            playerSnapshots.addMapMark(playerUid, savedMark);
        }
        if (ProtoWire.integer(requested, 7) != 0) {
            trackedMapMarks.add(markId);
            if (playerUid != null) {
                playerSnapshots.trackMapMark(playerUid, markId);
            }
        }
        push(MAP_MARK_ADD_NOTIFY, ProtoWire.writer().message(8, mark).toByteArray());
        respond(request.rpcId(), MAP_MARK_RESPONSE, ProtoWire.writer().message(10, mark).toByteArray());
    }

    private void handleRemoveMapMark(GameFrame request) throws IOException {
        ProtoWire.Writer removed = ProtoWire.writer();
        for (long rawMarkId : ProtoWire.integers(request.payload(), 7)) {
            int markId = Math.toIntExact(rawMarkId);
            customMapMarks.remove(markId);
            trackedMapMarks.remove(markId);
            if (playerUid != null) {
                playerSnapshots.removeMapMark(playerUid, markId);
            }
            removed.integer(9, markId);
        }
        ProtoWire.Writer marks = ProtoWire.writer();
        customMapMarks.values().forEach(mark -> marks.message(13, mark));
        push(MAP_MARK_INFO_NOTIFY, marks.toByteArray());
        respond(request.rpcId(), REMOVE_MAP_MARK_RESPONSE, removed.toByteArray());
    }

    private static byte[] mapMarkBytes(NativePlayerSnapshotService.MapMark mark) {
        return ProtoWire.writer()
                .float32(1, mark.x())
                .float32(2, mark.y())
                .float32(3, mark.z())
                .integer(4, mark.configId())
                .integer(5, mark.markId())
                .integer(6, mark.isTrace())
                .integer(7, mark.markType())
                .integer(8, mark.mapId())
                .bool(9, mark.locked())
                .integer(10, mark.state())
                .toByteArray();
    }

    private void handleExploreProgress(GameFrame request) throws IOException {
        ProtoWire.Writer levels = ProtoWire.writer();
        staticData.countryExploreLevels().forEach((country, level) -> levels.message(
                12,
                ProtoWire.writer().integer(1, country).integer(2, level).toByteArray()));
        push(EXPLORE_LEVEL_NOTIFY, levels.toByteArray());

        ProtoWire.Writer rewards = ProtoWire.writer();
        for (int rewardId : staticData.exploreProgressRewardIds()) {
            rewards.integer(14, rewardId);
        }
        push(EXPLORE_PROGRESS_REWARD_IDS_NOTIFY, rewards.toByteArray());

        ProtoWire.Writer response = ProtoWire.writer();
        for (long areaId : ProtoWire.integers(request.payload(), 3)) {
            response.message(10, ProtoWire.writer()
                    .integer(1, areaId)
                    .integer(3, 100)
                    .toByteArray());
        }
        respond(request.rpcId(), EXPLORE_PROGRESS_RESPONSE, response.toByteArray());
    }

    private void handleCountryExploreScore(GameFrame request) throws IOException {
        int countryId = Math.toIntExact(ProtoWire.integer(request.payload(), 1));
        Integer level = staticData.countryExploreLevels().get(countryId);
        if (level != null) {
            byte[] countryLevel = ProtoWire.writer()
                    .integer(1, countryId)
                    .integer(2, level)
                    .toByteArray();
            push(EXPLORE_LEVEL_NOTIFY, ProtoWire.writer().message(12, countryLevel).toByteArray());
        }
        NativeGameStaticData.CountryExploreScore score = staticData.countryExploreScore(countryId);
        ProtoWire.Writer response = ProtoWire.writer().integer(9, score.score());
        score.receivedThresholds().forEach((areaId, thresholds) -> {
            ProtoWire.Writer received = ProtoWire.writer().integer(1, areaId);
            thresholds.forEach(threshold -> received.integer(2, threshold));
            response.message(4, received.toByteArray());
        });
        respond(request.rpcId(), COUNTRY_EXPLORE_SCORE_INFO_RESPONSE, response.toByteArray());
    }

    private void handleReceiveAreaStageReward(GameFrame request) throws IOException {
        ProtoWire.Writer response = ProtoWire.writer();
        for (long rewardId : ProtoWire.integers(request.payload(), 14)) {
            response.integer(10, rewardId);
        }
        respond(request.rpcId(), RECEIVE_AREA_STAGE_REWARD_RESPONSE, response.toByteArray());
    }

    private void handleTowerSeasonUpdate(GameFrame request) throws IOException {
        // zigrika returns a present but empty TowerInfo; leaving the oneof
        // unset makes the client keep the map's tower layer in a loading state.
        respond(
                request.rpcId(),
                TOWER_SEASON_UPDATE_RESPONSE,
                ProtoWire.writer().message(11, new byte[0]).toByteArray());
    }

    private void handleDarkCoastDelivery(GameFrame request) throws IOException {
        long dragonPoolId = ProtoWire.integer(request.payload(), 15);
        byte[] dropItems = ProtoWire.writer().integer(1, dragonPoolId).toByteArray();
        respond(
                request.rpcId(),
                DARK_COAST_DELIVERY_RESPONSE,
                ProtoWire.writer().message(3, dropItems).toByteArray());
    }

    private void handleInfrV2Info(GameFrame request) throws IOException {
        byte[] fireInfo = ProtoWire.writer()
                .integer(2, 1)
                .integer(4, 2)
                .toByteArray();
        ProtoWire.Writer treeInfo = ProtoWire.writer();
        for (int treeId : staticData.infraV2TreeIds()) {
            treeInfo.message(1, ProtoWire.writer()
                    .integer(1, treeId)
                    .integer(2, 2)
                    .toByteArray());
        }
        byte[] infrInfo = ProtoWire.writer()
                .message(1, fireInfo)
                .message(2, treeInfo.toByteArray())
                .toByteArray();
        respond(
                request.rpcId(),
                INFR_V2_INFO_RESPONSE,
                ProtoWire.writer().message(9, infrInfo).toByteArray());
    }

    private void handleForgeInfo(GameFrame request) throws IOException {
        ProtoWire.Writer response = ProtoWire.writer();
        for (int formulaId : staticData.forgeFormulaIds()) {
            response.message(2, ProtoWire.writer()
                    .integer(1, formulaId)
                    .toByteArray());
            response.message(14, ProtoWire.writer()
                    .integer(1, formulaId)
                    .toByteArray());
        }
        respond(request.rpcId(), FORGE_INFO_RESPONSE, response.toByteArray());
    }

    private void handleGachaInfo(GameFrame request) throws IOException {
        ProtoWire.Writer response = ProtoWire.writer();
        if (playerUid != null) {
            GachaStaticData data = gachaService.staticData();
            for (NativeGachaService.Banner banner : gachaService.banners(playerUid)) {
                GachaStaticData.View selected = data.view(banner.poolId());
                if (selected == null) {
                    continue;
                }
                ProtoWire.Writer info = ProtoWire.writer()
                        .integer(1, banner.gachaId())
                        .integer(2, banner.dailyPulls())
                        .integer(3, banner.totalPulls())
                        .integer(4, data.costItemId(banner.gachaId(), selected.type()))
                        .integer(6, banner.poolId())
                        .string(12, gachaResourcesId(selected.type()));
                appendGachaConsumes(info, banner.gachaId(), selected.type());
                for (int poolId : data.pools(banner.gachaId())) {
                    GachaStaticData.View view = data.view(poolId);
                    if (view != null) {
                        info.message(7, gachaPoolInfo(view));
                    }
                }
                response.message(1, info.toByteArray());
            }
        }
        response.integerPresent(14, -1);
        respond(request.rpcId(), GACHA_INFO_RESPONSE, response.toByteArray());
    }

    private void handleGachaUsePool(GameFrame request) throws IOException {
        if (playerUid == null) {
            respond(request.rpcId(), GACHA_USE_POOL_RESPONSE,
                    ProtoWire.writer().integer(15, ERR_GACHA_POOL_CONFIG_NOT_FOUND).toByteArray());
            return;
        }
        int gachaId = Math.toIntExact(ProtoWire.integer(request.payload(), 1));
        int poolId = Math.toIntExact(ProtoWire.integer(request.payload(), 9));
        int error = gachaService.selectPool(playerUid, gachaId, poolId)
                ? 0
                : ERR_GACHA_POOL_NOT_BELONG_TO_GACHA;
        respond(request.rpcId(), GACHA_USE_POOL_RESPONSE,
                ProtoWire.writer().integer(15, error).toByteArray());
    }

    private void handleGachaPoolDetail(GameFrame request) throws IOException {
        int poolId = Math.toIntExact(ProtoWire.integer(request.payload(), 5));
        GachaStaticData data = gachaService.staticData();
        GachaStaticData.View view = data.view(poolId);
        if (view == null) {
            respond(request.rpcId(), GACHA_POOL_DETAIL_RESPONSE,
                    ProtoWire.writer().integer(2, ERR_GACHA_POOL_CONFIG_NOT_FOUND).toByteArray());
            return;
        }

        ProtoWire.Writer detail = ProtoWire.writer()
                .string(1, displayGachaText(view.summaryDescription(), gachaPoolDescription(view.type())))
                .string(7, "5-Star Convene Items")
                .string(8, "Featured 5-Star")
                .string(9, "4-Star Convene Items")
                .string(10, "Featured 4-Star")
                .string(11, "3-Star Convene Items")
                .string(12, "Available 3-Star");
        appendGachaDetailItems(detail, 2, data, view, GachaStaticData.RewardKind.ROLE, 5);
        appendGachaDetailItems(detail, 3, data, view, GachaStaticData.RewardKind.WEAPON, 5);
        appendGachaDetailItems(detail, 4, data, view, GachaStaticData.RewardKind.ROLE, 4);
        appendGachaDetailItems(detail, 5, data, view, GachaStaticData.RewardKind.WEAPON, 4);
        appendGachaDetailItems(detail, 6, data, view, GachaStaticData.RewardKind.WEAPON, 3);
        respond(request.rpcId(), GACHA_POOL_DETAIL_RESPONSE,
                ProtoWire.writer().message(7, detail.toByteArray()).toByteArray());
    }

    private void handleGacha(GameFrame request) throws IOException {
        if (playerUid == null) {
            respond(request.rpcId(), GACHA_RESPONSE,
                    ProtoWire.writer().integer(12, ERR_GACHA_POOL_CONFIG_NOT_FOUND).toByteArray());
            return;
        }
        int gachaId = Math.toIntExact(ProtoWire.integer(request.payload(), 13));
        int times = Math.toIntExact(ProtoWire.integer(request.payload(), 3));
        if (times != 1 && times != 10) {
            respond(request.rpcId(), GACHA_RESPONSE,
                    ProtoWire.writer().integer(12, ERR_GACHA_TIMES_NOT_SUPPORTED).toByteArray());
            return;
        }
        UUID requestId = UUID.nameUUIDFromBytes(("native-gacha:"
                + playerUid + ':' + conversationId + ':' + request.rpcId() + ':' + gachaId + ':' + times)
                .getBytes(StandardCharsets.UTF_8));
        try {
            GachaTransactionService.GachaResult result =
                    gachaService.pull(playerUid, requestId, gachaId, times);
            ProtoWire.Writer response = ProtoWire.writer();
            for (GachaTransactionService.PullReward reward : result.rewards()) {
                byte[] gachaReward = ProtoWire.writer()
                        .integer(1, reward.itemId())
                        .integer(2, 1)
                        .toByteArray();
                response.message(9, ProtoWire.writer().message(1, gachaReward).toByteArray());
            }

            playerSnapshot = playerSnapshots.load(playerUid);
            push(NORMAL_ITEM_UPDATE_NOTIFY, normalItems(playerSnapshot, 4, true));
            push(ROLE_LIST_NOTIFY, roleList(playerSnapshot));
            pushNewGachaWeapons(result);
            respond(request.rpcId(), GACHA_RESPONSE, response.toByteArray());
        } catch (AssetException exception) {
            int error = switch (exception.code()) {
                case "INVALID_GACHA_REQUEST", "NOVICE_TEN_PULL_ONLY" -> ERR_GACHA_TIMES_NOT_SUPPORTED;
                case "INSUFFICIENT_GACHA_ITEM" -> ERR_COUPON_NOT_ENOUGH;
                default -> ERR_GACHA_POOL_CONFIG_NOT_FOUND;
            };
            respond(request.rpcId(), GACHA_RESPONSE,
                    ProtoWire.writer().integer(12, error).toByteArray());
        }
    }

    private void pushNewGachaWeapons(GachaTransactionService.GachaResult result) throws IOException {
        ProtoWire.Writer added = ProtoWire.writer();
        int count = 0;
        for (GachaTransactionService.PullReward reward : result.rewards()) {
            if (!"WEAPON".equals(reward.kind()) || reward.instanceUid() == null) {
                continue;
            }
            NativePlayerSnapshotService.Weapon weapon = playerSnapshot.weapons().stream()
                    .filter(candidate -> candidate.weaponUid() == reward.instanceUid())
                    .findFirst()
                    .orElse(null);
            if (weapon != null) {
                added.message(11, weaponItem(weapon));
                count++;
            }
        }
        if (count != 0) {
            push(WEAPON_ITEM_ADD_NOTIFY, added.toByteArray());
        }
    }

    private static void appendGachaConsumes(ProtoWire.Writer info, int gachaId, int viewType) {
        if (viewType == 1) {
            info.message(5, ProtoWire.writer().integer(1, 10).integer(2, 8).toByteArray());
        } else if (viewType == 6 && gachaId == 5) {
            info.message(5, ProtoWire.writer().integer(1, 1).integer(2, 1).toByteArray());
        } else {
            info.message(5, ProtoWire.writer().integer(1, 1).integer(2, 1).toByteArray());
            info.message(5, ProtoWire.writer().integer(1, 10).integer(2, 10).toByteArray());
        }
    }

    private static byte[] gachaPoolInfo(GachaStaticData.View view) {
        ProtoWire.Writer pool = ProtoWire.writer()
                .integer(1, view.id())
                .string(4, displayGachaText(view.summaryTitle(), gachaPoolTitle(view.type())))
                .string(5, displayGachaText(view.summaryDescription(), gachaPoolDescription(view.type())))
                .integer(6, view.type())
                .string(7, view.themeColor());
        view.showIds().forEach(id -> pool.integer(8, id));
        view.upIds().forEach(id -> pool.integer(9, id));
        view.previewIds().forEach(id -> pool.integer(10, id));
        return pool.toByteArray();
    }

    private static void appendGachaDetailItems(
            ProtoWire.Writer detail,
            int field,
            GachaStaticData data,
            GachaStaticData.View view,
            GachaStaticData.RewardKind kind,
            int rarity) {
        for (GachaStaticData.RewardDefinition reward : data.detailRewards(view, kind, rarity)) {
            detail.message(field, ProtoWire.writer()
                    .integer(1, reward.itemId())
                    .bool(2, data.isUp(view, reward.itemId()))
                    .toByteArray());
        }
    }

    private static String displayGachaText(String configured, String fallback) {
        return configured == null || configured.isBlank()
                || configured.startsWith("Text_")
                || configured.toUpperCase(java.util.Locale.ROOT).contains("DNT")
                ? fallback
                : configured;
    }

    private static String gachaPoolTitle(int type) {
        return switch (type) {
            case 1 -> "Novice Convene";
            case 2, 7, 9, 11 -> "Featured Resonator Convene";
            case 3, 8, 10, 12 -> "Featured Weapon Convene";
            case 4 -> "Standard Resonator Convene";
            case 5 -> "Standard Weapon Convene";
            case 6 -> "Beginner's Choice Convene";
            default -> "Convene";
        };
    }

    private static String gachaPoolDescription(int type) {
        return switch (type) {
            case 1 -> "Novice Convene";
            case 2, 7, 9, 11 -> "Every 10 Convenes guarantees a\n4-Star or above item.\n"
                    + "A 5-Star Character is guaranteed\nwithin 80 Convenes.";
            case 3, 8, 10, 12 -> "Featured Weapon Convene Event";
            case 4 -> "Standard Resonator Convene";
            case 5 -> "Standard Weapon Convene";
            case 6 -> "Beginner's Choice Convene";
            default -> "Convene Event";
        };
    }

    private static String gachaResourcesId(int type) {
        return switch (type) {
            case 2, 7, 9, 11 -> "UiItem_RoleUpGachaPool";
            case 3, 8, 10, 12 -> "UiItem_WeaponGachaPool";
            case 1 -> "UiItem_NewPlayerGachaPool";
            default -> "UiItem_BaseGachaPool";
        };
    }

    private static byte[] weaponItem(NativePlayerSnapshotService.Weapon weapon) {
        return ProtoWire.writer()
                .integer(1, weapon.itemId())
                .integer(2, weapon.weaponUid())
                .integer(3, weapon.functionValue())
                .integer(4, weapon.level())
                .integer(5, weapon.experience())
                .integer(6, weapon.breach())
                .integer(7, weapon.resonanceLevel())
                .integer(8, weapon.equippedRoleId())
                .toByteArray();
    }

    private void handleCombatSendPack(GameFrame request) throws IOException {
        ProtoWire.Writer received = ProtoWire.writer();
        for (byte[] sendData : ProtoWire.messages(request.payload(), 14)) {
            byte[] pushData = ProtoWire.bytes(sendData, 2);
            if (pushData.length != 0) {
                handleCombatPush(pushData);
            }

            byte[] requestData = ProtoWire.bytes(sendData, 3);
            if (requestData.length == 0) {
                continue;
            }
            ProtoWire.LengthDelimitedField message = ProtoWire.firstMessageInRange(requestData, 3, 99);
            if (message == null) {
                continue;
            }

            int responseField = message.number() == 99 ? 100 : message.number();
            byte[] responsePayload = combatResponsePayload(message.number(), message.value());
            ProtoWire.Writer responseData = ProtoWire.writer();
            byte[] common = ProtoWire.bytes(requestData, 1);
            if (common.length != 0) {
                responseData.message(1, common);
            }
            responseData.integer(2, ProtoWire.integer(requestData, 2));
            responseData.message(responseField, responsePayload);

            byte[] receiveData = ProtoWire.writer()
                    .message(3, responseData.toByteArray())
                    .toByteArray();
            received.message(5, receiveData);
        }
        respond(
                request.rpcId(),
                COMBAT_SEND_PACK_RESPONSE,
                ProtoWire.writer().message(14, received.toByteArray()).toByteArray());
    }

    private void handleCombatPush(byte[] pushData) {
        byte[] relativeTimeStop = ProtoWire.bytes(pushData, 47);
        if (relativeTimeStop.length != 0) {
            setTimeDilation(ProtoWire.float32(relativeTimeStop, 15));
        }
    }

    private void setTimeDilation(float nextDilation) {
        sceneFlowTimestampMs = currentFlowTimestamp();
        sceneFlowChangedNanos = System.nanoTime();
        timeDilation = Math.max(nextDilation, 0.0f);
    }

    private long currentFlowTimestamp() {
        long elapsedNanos = System.nanoTime() - sceneFlowChangedNanos;
        return sceneFlowTimestampMs + (long) ((elapsedNanos / 1_000_000.0) * timeDilation);
    }

    private byte[] combatResponsePayload(int requestField, byte[] requestPayload) {
        if (requestField == 11) {
            ProtoWire.Writer response = ProtoWire.writer();
            byte[] skillInfo = ProtoWire.bytes(requestPayload, 15);
            if (skillInfo.length != 0) {
                response.message(15, skillInfo);
            }
            response.integer(13, ProtoWire.integer(requestPayload, 5));
            return response.toByteArray();
        }
        if (requestField == 12) {
            ProtoWire.Writer response = ProtoWire.writer();
            byte[] skillInfo = ProtoWire.bytes(requestPayload, 1);
            if (skillInfo.length != 0) {
                response.message(3, skillInfo);
            }
            response.integer(12, ProtoWire.integer(requestPayload, 10));
            return response.toByteArray();
        }
        if (requestField == 66) {
            int roleId = Math.toIntExact(ProtoWire.integer(requestPayload, 8));
            boolean knownRole = playerSnapshot != null && playerSnapshot.roles().stream()
                    .anyMatch(role -> role.roleId() == roleId && role.entityId() > 0);
            if (knownRole) {
                playerSnapshot = playerSnapshot.withCurrentRole(roleId);
                playerSnapshots.updateCurrentRole(playerUid, playerSnapshot.formationIndex(), roleId);
                return ProtoWire.writer().integer(13, roleId).toByteArray();
            }
        }
        if (requestField == 39) {
            return ProtoWire.writer()
                    .integer(9, ProtoWire.integer(requestPayload, 3))
                    .integer(11, ProtoWire.integer(requestPayload, 1))
                    .toByteArray();
        }
        if (requestField == 40) {
            return ProtoWire.writer()
                    .integer(1, ProtoWire.integer(requestPayload, 9))
                    .integer(2, ProtoWire.integer(requestPayload, 5))
                    .toByteArray();
        }
        if (requestField == 41) {
            return ProtoWire.writer()
                    .integer(5, ProtoWire.integer(requestPayload, 11))
                    .toByteArray();
        }
        if (requestField == 63) {
            return ProtoWire.writer()
                    .integer(4, ProtoWire.integer(requestPayload, 5))
                    .integer(12, ProtoWire.integer(requestPayload, 10))
                    .toByteArray();
        }
        if (requestField == 71) {
            return ProtoWire.writer()
                    .integer(13, ProtoWire.integer(requestPayload, 15))
                    .integer(7, ProtoWire.integer(requestPayload, 1))
                    .toByteArray();
        }
        return new byte[0];
    }

    private void persistTransformIfDue(boolean force) {
        if (!transformDirty || playerSnapshot == null || playerUid == null) {
            return;
        }
        long now = System.nanoTime();
        if (!force && now < nextTransformPersistAttemptNanos) {
            return;
        }
        if (!force && now - lastTransformPersistNanos < java.time.Duration.ofMillis(500).toNanos()) {
            return;
        }
        try {
            playerSnapshot = playerSnapshots.persistTransform(playerSnapshot);
            lastTransformPersistNanos = now;
            nextTransformPersistAttemptNanos = 0;
            transformDirty = false;
        } catch (RuntimeException exception) {
            nextTransformPersistAttemptNanos = now + java.time.Duration.ofSeconds(5).toNanos();
            log.warn(
                    "GAME_UDP_POSITION_SAVE deferred uid={} retrySeconds=5",
                    playerUid,
                    exception);
        }
    }

    static byte[] entityActiveResponse(
            NativePlayerSnapshotService.PlayerSnapshot snapshot,
            long entityId) throws IOException {
        ProtoWire.Writer response = ProtoWire.writer();
        if (entityId == 2 || entityId == 4) {
            byte[] hiddenPosition = vector(-10000, -10000, -10000);
            response.message(2, hiddenPosition)
                    .message(4, new byte[0]);
            appendSceneSupportComponents(response);
            response.bool(12, entityId == 2);
            return response.toByteArray();
        }

        NativePlayerSnapshotService.FightRole role = snapshot.roles().stream()
                .filter(candidate -> candidate.entityId() == entityId)
                .findFirst()
                .orElseThrow(() -> new IOException("EntityActive referenced unknown entity " + entityId));
        response.message(2, vector(snapshot.x(), snapshot.y(), snapshot.z()))
                .message(4, rotation(snapshot));
        appendRoleComponents(response, role);
        response.bool(12, true);
        return response.toByteArray();
    }

    private static byte[] basicInfo(NativePlayerSnapshotService.PlayerSnapshot snapshot) {
        ProtoWire.Writer writer = ProtoWire.writer().integer(15, snapshot.uid());
        writer.message(14, playerIntAttribute(0, snapshot.level()));
        writer.message(14, playerStringAttribute(7, snapshot.displayName()));
        writer.message(14, playerIntAttribute(9, snapshot.gender()));
        writer.message(14, playerIntAttribute(10, 8));
        writer.message(14, playerIntAttribute(11, 8));
        return writer.toByteArray();
    }

    private byte[] roleList(NativePlayerSnapshotService.PlayerSnapshot snapshot) {
        ProtoWire.Writer list = ProtoWire.writer();
        int selectedMainRole = staticData.selectedMainRole(snapshot);
        for (NativePlayerSnapshotService.FightRole role : snapshot.roles()) {
            if (role.roleId() < 1000 || role.roleId() > 1999) {
                continue;
            }
            if (staticData.isMainRole(role.roleId()) && role.roleId() != selectedMainRole) {
                continue;
            }
            ProtoWire.Writer roleInfo = ProtoWire.writer()
                    .integer(1, role.roleId())
                    .integer(3, role.level())
                    .integer(4, role.experience())
                    .integer(5, role.breakthrough())
                    .integer(10, role.favor())
                    .integer(21, role.skinId());
            if (role.skills().isEmpty()) {
                for (int skillId : staticData.roleSkillIds(role.roleId())) {
                    roleInfo.message(6, integerPair(skillId, 1));
                }
            } else {
                for (NativePlayerSnapshotService.SkillLevel skill : role.skills()) {
                    roleInfo.message(6, integerPair(skill.skillId(), skill.level()));
                }
            }
            if (role.baseProps().isEmpty()) {
                roleInfo.message(14, integerPair(1, role.level()));
                roleInfo.message(14, integerPair(2, 20000));
                roleInfo.message(14, integerPair(3, 20000));
                roleInfo.message(14, integerPair(7, 1000));
                roleInfo.message(14, integerPair(8, 500));
                roleInfo.message(14, integerPair(9, 15000));
                roleInfo.message(14, integerPair(10, 1000));
            } else {
                for (int type = 0; type < role.baseProps().size(); type++) {
                    roleInfo.message(14, integerPair(type, role.baseProps().get(type)));
                }
            }
            for (int type = 0; type < role.addProps().size(); type++) {
                if (role.addProps().get(type) != 0) {
                    roleInfo.message(15, integerPair(type, role.addProps().get(type)));
                }
            }
            list.message(7, roleInfo.toByteArray());
        }
        return list.toByteArray();
    }

    private static byte[] integerPair(int key, int value) {
        return ProtoWire.writer()
                .integer(1, key)
                .integer(2, value)
                .toByteArray();
    }

    private byte[] timeCheck() {
        long now = Instant.now().toEpochMilli();
        return ProtoWire.writer()
                .integer(6, now)
                .integer(5, now)
                .integer(15, now)
                .integer(4, currentFlowTimestamp())
                .toByteArray();
    }

    private static byte[] updateFormation(NativePlayerSnapshotService.PlayerSnapshot snapshot) {
        ProtoWire.Writer formation = ProtoWire.writer()
                .integer(1, snapshot.formationIndex() + 1)
                .integer(2, snapshot.currentRole())
                .bool(4, true);
        for (NativePlayerSnapshotService.FightRole role : snapshot.roles()) {
            if (role.entityId() <= 0) {
                continue;
            }
            int maxHp = role.baseProps().size() > 2
                    ? role.baseProps().get(2) + roleAddProp(role, 2)
                    : 20000;
            int currentHp = role.baseProps().size() > 3
                    ? role.baseProps().get(3) + roleAddProp(role, 3)
                    : maxHp;
            byte[] info = ProtoWire.writer()
                    .integer(1, role.roleId())
                    .integer(2, maxHp)
                    .integer(3, currentHp)
                    .integer(4, role.level())
                    .integer(5, role.skinId())
                    .integer(6, role.skillBranch())
                    .integer(7, role.weaponId())
                    .integer(8, role.weaponBreach())
                    .toByteArray();
            formation.message(3, info);
        }
        byte[] playerFormations = ProtoWire.writer()
                .integer(1, snapshot.uid())
                .message(2, formation.toByteArray())
                .toByteArray();
        return ProtoWire.writer().message(4, playerFormations).toByteArray();
    }

    private static byte[] fightFormation(NativePlayerSnapshotService.PlayerSnapshot snapshot) {
        ProtoWire.Writer formation = ProtoWire.writer()
                .integer(1, snapshot.formationIndex() + 1)
                .integer(2, snapshot.currentRole())
                .bool(4, true);
        for (NativePlayerSnapshotService.FightRole role : snapshot.roles()) {
            if (role.entityId() > 0) {
                formation.integer(3, role.roleId());
            }
        }
        return formation.toByteArray();
    }

    private static byte[] formationAttributes() {
        ProtoWire.Writer notify = ProtoWire.writer().integer(10, 1534854458);
        notify.message(14, formationAttribute(1, 2400, 24000, 24000, 22000));
        notify.message(14, formationAttribute(10, 2400, 7000, 15000, 7000));
        notify.message(14, formationAttribute(14, 0, 10000, 10000, 10000));
        return notify.toByteArray();
    }

    private static byte[] formationAttribute(
            int id,
            int ratio,
            int baseMax,
            int max,
            int current) {
        return ProtoWire.writer()
                .integer(1, id)
                .integer(2, ratio)
                .integer(3, baseMax)
                .integer(4, max)
                .integer(5, current)
                .toByteArray();
    }

    private static byte[] playerIntAttribute(int key, int value) {
        return ProtoWire.writer()
                .integer(1, key)
                .integer(3, value)
                .toByteArray();
    }

    private static byte[] playerStringAttribute(int key, String value) {
        return ProtoWire.writer()
                .integer(1, key)
                .integer(2, 1)
                .string(4, value == null ? "" : value)
                .toByteArray();
    }

    private static byte[] joinScene(NativePlayerSnapshotService.PlayerSnapshot snapshot) {
        ProtoWire.Writer fightRoles = ProtoWire.writer()
                .integer(1, 1)
                .integer(3, snapshot.currentRole())
                .integerPresent(4, 0);
        for (NativePlayerSnapshotService.FightRole role : snapshot.roles()) {
            if (role.entityId() <= 0) {
                continue;
            }
            byte[] fightRole = ProtoWire.writer()
                    .integer(1, role.roleId())
                    .integer(2, role.entityId())
                    .bool(3, role.onStageWithoutControl())
                    .toByteArray();
            fightRoles.message(2, fightRole);
        }

        byte[] location = vector(snapshot.x(), snapshot.y(), snapshot.z());
        byte[] rotation = rotation(snapshot);
        byte[] player = ProtoWire.writer()
                .integer(1, snapshot.uid())
                .string(2, snapshot.displayName() == null ? "" : snapshot.displayName())
                .integer(4, snapshot.level())
                .message(7, location)
                .integer(9, 1)
                .message(11, fightRoles.toByteArray())
                .message(13, rotation)
                .integer(14, 1)
                .integer(15, snapshot.currentRole())
                .message(16, new byte[0])
                .message(17, new byte[0])
                .toByteArray();
        byte[] time = ProtoWire.writer().integer(1, 8).toByteArray();
        ProtoWire.Writer aoi = ProtoWire.writer();
        aoi.message(3, sceneSupportEntity(
                2,
                14750001,
                11,
                snapshot,
                true));
        aoi.message(3, sceneSupportEntity(
                4,
                14000169,
                12,
                snapshot,
                false));
        for (NativePlayerSnapshotService.FightRole role : snapshot.roles()) {
            if (role.entityId() <= 0) {
                continue;
            }
            aoi.message(3, roleEntity(snapshot, role));
        }

        byte[] scene = ProtoWire.writer()
                .integer(2, snapshot.instanceId())
                .message(4, player)
                .message(11, aoi.toByteArray())
                .integerPresent(13, 0)
                .message(14, time)
                .integer(21, snapshot.uid())
                .integer(24, 2)
                .toByteArray();
        return ProtoWire.writer()
                .message(5, scene)
                .message(15, new byte[0])
                .toByteArray();
    }

    private static byte[] sceneSupportEntity(
            long entityId,
            int configId,
            int entityType,
            NativePlayerSnapshotService.PlayerSnapshot snapshot,
            boolean visible) {
        byte[] hiddenPosition = vector(-10000, -10000, -10000);
        ProtoWire.Writer entity = ProtoWire.writer()
                .integer(1, entityId)
                .integer(2, configId)
                .integer(3, 4)
                .integer(4, entityType)
                .message(5, hiddenPosition)
                .message(6, new byte[0])
                .message(7, hiddenPosition)
                .bool(9, visible)
                .integer(10, snapshot.uid())
                .integerPresent(13, 0)
                .message(14, new byte[0])
                .integerPresent(20, 0)
                .message(22, vector(0, 0, -1))
                .bool(24, true);
        appendSceneSupportComponents(entity);
        return entity.toByteArray();
    }

    private static byte[] roleEntity(
            NativePlayerSnapshotService.PlayerSnapshot snapshot,
            NativePlayerSnapshotService.FightRole role) {
        byte[] location = vector(snapshot.x(), snapshot.y(), snapshot.z());
        ProtoWire.Writer binder = ProtoWire.writer()
                .integer(1, 1)
                .integer(1, 2)
                .integer(1, 1)
                .integer(1, 2);

        ProtoWire.Writer entity = ProtoWire.writer()
                .integer(1, role.entityId())
                .integer(2, role.roleId())
                .integer(3, 3)
                .integerPresent(4, 0)
                .message(5, location)
                .message(6, rotation(snapshot))
                .message(7, location)
                .bool(9, true)
                .integer(10, snapshot.uid())
                .integerPresent(13, 0)
                .message(14, new byte[0])
                .integerPresent(20, 0)
                .message(22, vector(0, 0, -1))
                .bool(24, true);
        appendRoleComponents(entity, role, binder.toByteArray());
        return entity.toByteArray();
    }

    private static void appendSceneSupportComponents(ProtoWire.Writer writer) {
        writer.message(11, component(1, basicAttributes(1)))
                .message(11, component(15, new byte[0]));
    }

    private static void appendRoleComponents(
            ProtoWire.Writer writer,
            NativePlayerSnapshotService.FightRole role) {
        ProtoWire.Writer binder = ProtoWire.writer()
                .integer(1, 1)
                .integer(1, 2)
                .integer(1, 1)
                .integer(1, 2);
        appendRoleComponents(writer, role, binder.toByteArray());
    }

    private static void appendRoleComponents(
            ProtoWire.Writer writer,
            NativePlayerSnapshotService.FightRole role,
            byte[] binder) {
        writer.message(11, component(1, attributes(role)))
                .message(11, component(6, new byte[0]))
                .message(11, component(15, new byte[0]))
                .message(11, component(19, new byte[0]))
                .message(11, component(23, ProtoWire.writer()
                        .integer(1, role.weaponId())
                        .integer(2, role.weaponBreach())
                        .toByteArray()))
                .message(11, component(25, new byte[0]))
                .message(11, component(39, new byte[0]))
                .message(11, component(50, binder))
                .message(11, component(58, new byte[0]));
    }

    private static byte[] attributes(NativePlayerSnapshotService.FightRole role) {
        ProtoWire.Writer attributes = ProtoWire.writer();
        if (!role.baseProps().isEmpty()) {
            for (int type = 0; type < role.baseProps().size(); type++) {
                attributes.message(4, attribute(
                        type,
                        role.baseProps().get(type),
                        roleAddProp(role, type)));
            }
        } else {
            attributes.message(4, attribute(1, Math.max(role.level(), 1)));
            attributes.message(4, attribute(2, 20000));
            attributes.message(4, attribute(3, 20000));
            attributes.message(4, attribute(7, 1000));
            attributes.message(4, attribute(8, 500));
            attributes.message(4, attribute(9, 15000));
            attributes.message(4, attribute(10, 1000));
        }
        return attributes.toByteArray();
    }

    private static byte[] basicAttributes(int level) {
        return ProtoWire.writer()
                .message(4, attribute(1, level))
                .toByteArray();
    }

    private static byte[] attribute(int type, int value) {
        return attribute(type, value, 0);
    }

    private static byte[] attribute(int type, int value, int increment) {
        return ProtoWire.writer()
                .integer(1, type)
                .integer(2, value)
                .integer(3, increment)
                .integer(4, (long) value + increment)
                .toByteArray();
    }

    private static int roleAddProp(NativePlayerSnapshotService.FightRole role, int type) {
        return type < role.addProps().size() ? role.addProps().get(type) : 0;
    }

    private static byte[] component(int componentField, byte[] payload) {
        return ProtoWire.writer().message(componentField, payload).toByteArray();
    }

    private static byte[] rotation(NativePlayerSnapshotService.PlayerSnapshot snapshot) {
        return ProtoWire.writer()
                .float32(1, snapshot.pitch())
                .float32(2, snapshot.yaw())
                .float32(3, snapshot.roll())
                .toByteArray();
    }

    private static byte[] vector(double x, double y, double z) {
        return ProtoWire.writer()
                .float32(1, x)
                .float32(2, y)
                .float32(3, z)
                .toByteArray();
    }

    private void respond(int rpcId, int messageId, byte[] payload) throws IOException {
        send(new GameFrame(GameFrame.Type.RESPONSE, ++serverSequence, rpcId, messageId, payload));
    }

    private void push(int messageId, byte[] payload) throws IOException {
        send(new GameFrame(GameFrame.Type.PUSH, ++serverSequence, 0, messageId, payload));
    }

    private void send(GameFrame frame) throws IOException {
        byte[] bytes = codec.encode(frame, sessionKey);
        ByteBuf input = Unpooled.wrappedBuffer(bytes);
        try {
            int result = kcp.send(input);
            if (result < 0) {
                throw new IOException("KCP send failed: " + result);
            }
        } finally {
            input.release();
        }
        kcp.update(elapsedMilliseconds());
    }

    private void writeDatagram(ByteBuf data, Kcp ignored) {
        try {
            ByteBuffer packet = data.nioBuffer();
            channel.send(packet, remote);
        } catch (IOException exception) {
            log.warn("GAME_UDP_SEND failed conv={} remote={}", conversationId, remote, exception);
        } finally {
            data.release();
        }
    }

    private int elapsedMilliseconds() {
        return (int) ((System.nanoTime() - startedAtNanos) / 1_000_000L);
    }

    private void ensureOpen() throws IOException {
        if (closed) {
            throw new IOException("Game session is closed");
        }
    }

    @Override
    public void close() {
        if (!closed) {
            try {
                persistTransformIfDue(true);
            } catch (RuntimeException exception) {
                log.warn("GAME_UDP_POSITION_SAVE failed uid={}", playerUid, exception);
            }
            closed = true;
            kcp.release();
        }
    }
}
