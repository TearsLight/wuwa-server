package com.imzako.wuwa.gateway;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.springframework.stereotype.Service;

import com.imzako.wuwa.assets.AssetTransactionService;

@Service
public class NativePlayerSnapshotService {

    private static final int DEFAULT_INSTANCE_ID = 8;
    private static final double DEFAULT_POSITION_X = -143_200.0;
    private static final double DEFAULT_POSITION_Y = 63_380.0;
    private static final double DEFAULT_POSITION_Z = 7_610.0;
    private static final double DEFAULT_YAW = 45.0;

    private static final Table<?> PLAYERS = table("players");
    private static final Table<?> LAST_SCENES = table("player_last_scene");
    private static final Table<?> FORMATIONS = table("formations");
    private static final Table<?> FORMATION_SLOTS = table("formation_slots");
    private static final Table<?> ROLES = table("player_roles");
    private static final Table<?> WEAPONS = table("player_weapons");
    private static final Table<?> TELEPORTERS = table("teleporter_progress");
    private static final Table<?> ITEMS = table("player_items");
    private static final Table<?> ECHOES = table("player_echoes");
    private static final Table<?> ECHO_PROPERTIES = table("player_echo_properties");
    private static final Table<?> MAP_MARKS = table("map_marks");
    private static final Table<?> MAP_TRACKING = table("map_tracking");
    private static final Table<?> QUESTS = table("quest_progress");

    private static final Field<Long> UID = field("players.uid", Long.class);
    private static final Field<String> DISPLAY_NAME = field("players.display_name", String.class);
    private static final Field<Integer> LEVEL = field("players.level", Integer.class);
    private static final Field<String> PLAYER_BASIC_ZON = field("players.legacy_basic_info", String.class);
    private static final Field<Long> SCENE_PLAYER_UID = field("player_last_scene.player_uid", Long.class);
    private static final Field<Integer> INSTANCE_ID = field("player_last_scene.instance_id", Integer.class);
    private static final Field<Double> POSITION_X = field("player_last_scene.position_x", Double.class);
    private static final Field<Double> POSITION_Y = field("player_last_scene.position_y", Double.class);
    private static final Field<Double> POSITION_Z = field("player_last_scene.position_z", Double.class);
    private static final Field<Double> ROTATION_X = field("player_last_scene.rotation_x", Double.class);
    private static final Field<Double> ROTATION_Y = field("player_last_scene.rotation_y", Double.class);
    private static final Field<Double> ROTATION_Z = field("player_last_scene.rotation_z", Double.class);
    private static final Field<String> SCENE_INSTANCE_RAW =
            field("player_last_scene.legacy_scene_instance", String.class);
    private static final Field<OffsetDateTime> SCENE_INSTANCE_SOURCE_AT =
            field("player_last_scene.scene_instance_source_updated_at", OffsetDateTime.class);
    // PostgreSQL does not allow table-qualified target columns in UPDATE SET.
    private static final Field<Integer> UPDATE_INSTANCE_ID = field("instance_id", Integer.class);
    private static final Field<Double> UPDATE_POSITION_X = field("position_x", Double.class);
    private static final Field<Double> UPDATE_POSITION_Y = field("position_y", Double.class);
    private static final Field<Double> UPDATE_POSITION_Z = field("position_z", Double.class);
    private static final Field<Double> UPDATE_ROTATION_X = field("rotation_x", Double.class);
    private static final Field<Double> UPDATE_ROTATION_Y = field("rotation_y", Double.class);
    private static final Field<Double> UPDATE_ROTATION_Z = field("rotation_z", Double.class);
    private static final Field<String> UPDATE_SCENE_INSTANCE_RAW =
            field("legacy_scene_instance", String.class);
    private static final Field<OffsetDateTime> UPDATE_SCENE_INSTANCE_SOURCE_AT =
            field("scene_instance_source_updated_at", OffsetDateTime.class);
    private static final Field<OffsetDateTime> UPDATE_SCENE_UPDATED_AT =
            field("updated_at", OffsetDateTime.class);
    // PostgreSQL also rejects qualified target columns in INSERT lists and
    // ON CONFLICT clauses, so writes use unqualified field names.
    private static final Field<Long> INSERT_TELEPORTER_PLAYER_UID = field("player_uid", Long.class);
    private static final Field<Integer> INSERT_TELEPORTER_ID = field("teleporter_id", Integer.class);
    private static final Field<Long> INSERT_TRACK_PLAYER_UID = field("player_uid", Long.class);
    private static final Field<Integer> INSERT_TRACK_MARK_ID = field("mark_id", Integer.class);
    private static final Field<Long> INSERT_MARK_PLAYER_UID = field("player_uid", Long.class);
    private static final Field<Integer> INSERT_MARK_ID = field("mark_id", Integer.class);
    private static final Field<Integer> INSERT_MARK_MAP_ID = field("map_id", Integer.class);
    private static final Field<Integer> INSERT_MARK_TYPE = field("mark_type", Integer.class);
    private static final Field<Integer> INSERT_MARK_CONFIG_ID = field("config_id", Integer.class);
    private static final Field<Float> INSERT_MARK_X = field("position_x", Float.class);
    private static final Field<Float> INSERT_MARK_Y = field("position_y", Float.class);
    private static final Field<Float> INSERT_MARK_Z = field("position_z", Float.class);
    private static final Field<Integer> INSERT_MARK_IS_TRACE = field("is_trace", Integer.class);
    private static final Field<Boolean> INSERT_MARK_LOCKED = field("locked", Boolean.class);
    private static final Field<Integer> INSERT_MARK_STATE = field("state", Integer.class);
    private static final Field<Long> FORMATION_PLAYER_UID = field("formations.player_uid", Long.class);
    private static final Field<Short> FORMATION_INDEX = field("formations.formation_index", Short.class);
    private static final Field<Integer> CURRENT_ROLE_ID = field("formations.current_role_id", Integer.class);
    private static final Field<Boolean> IS_CURRENT = field("formations.is_current", Boolean.class);
    private static final Field<Long> SLOT_PLAYER_UID = field("formation_slots.player_uid", Long.class);
    private static final Field<Short> SLOT_FORMATION_INDEX = field("formation_slots.formation_index", Short.class);
    private static final Field<Short> SLOT_INDEX = field("formation_slots.slot_index", Short.class);
    private static final Field<Integer> ROLE_ID = field("formation_slots.role_id", Integer.class);
    private static final Field<Long> ENTITY_ID = field("formation_slots.entity_id", Long.class);
    private static final Field<Boolean> ON_STAGE_WITHOUT_CONTROL =
            field("formation_slots.on_stage_without_control", Boolean.class);
    private static final Field<Long> ROLE_PLAYER_UID = field("player_roles.player_uid", Long.class);
    private static final Field<Integer> ASSET_ROLE_ID = field("player_roles.role_id", Integer.class);
    private static final Field<Integer> ROLE_LEVEL = field("player_roles.level", Integer.class);
    private static final Field<Long> ROLE_EXPERIENCE = field("player_roles.experience", Long.class);
    private static final Field<Integer> ROLE_BREAKTHROUGH = field("player_roles.breakthrough", Integer.class);
    private static final Field<Integer> ROLE_FAVOR = field("player_roles.favor", Integer.class);
    private static final Field<Integer> ROLE_SKIN_ID = field("player_roles.role_skin_id", Integer.class);
    private static final Field<String> ROLE_LEGACY_ZON = field("player_roles.legacy_zon", String.class);
    private static final Field<Integer> EQUIPPED_WEAPON_UID =
            field("player_roles.equipped_weapon_uid", Integer.class);
    private static final Field<Long> WEAPON_PLAYER_UID = field("player_weapons.player_uid", Long.class);
    private static final Field<Integer> WEAPON_UID = field("player_weapons.weapon_uid", Integer.class);
    private static final Field<Integer> WEAPON_ITEM_ID = field("player_weapons.item_id", Integer.class);
    private static final Field<Integer> WEAPON_BREACH = field("player_weapons.breach", Integer.class);
    private static final Field<Integer> WEAPON_FUNCTION_VALUE =
            field("player_weapons.function_value", Integer.class);
    private static final Field<Integer> WEAPON_LEVEL = field("player_weapons.level", Integer.class);
    private static final Field<Long> WEAPON_EXPERIENCE = field("player_weapons.experience", Long.class);
    private static final Field<Integer> WEAPON_RESONANCE_LEVEL =
            field("player_weapons.resonance_level", Integer.class);
    private static final Field<Integer> WEAPON_EQUIPPED_ROLE_ID =
            field("player_weapons.equipped_role_id", Integer.class);
    private static final Field<Long> TELEPORTER_PLAYER_UID = field("teleporter_progress.player_uid", Long.class);
    private static final Field<Integer> TELEPORTER_ID = field("teleporter_progress.teleporter_id", Integer.class);
    private static final Field<Long> ITEM_PLAYER_UID = field("player_items.player_uid", Long.class);
    private static final Field<Integer> ITEM_ID = field("player_items.item_id", Integer.class);
    private static final Field<Long> ITEM_QUANTITY = field("player_items.quantity", Long.class);
    private static final Field<Long> ECHO_PLAYER_UID = field("player_echoes.player_uid", Long.class);
    private static final Field<Integer> ECHO_UID = field("player_echoes.echo_uid", Integer.class);
    private static final Field<Integer> ECHO_ITEM_ID = field("player_echoes.item_id", Integer.class);
    private static final Field<Integer> ECHO_FUNCTION_VALUE = field("player_echoes.function_value", Integer.class);
    private static final Field<Integer> ECHO_LEVEL = field("player_echoes.level", Integer.class);
    private static final Field<Long> ECHO_EXPERIENCE = field("player_echoes.experience", Long.class);
    private static final Field<Integer> ECHO_FETTER_GROUP_ID = field("player_echoes.fetter_group_id", Integer.class);
    private static final Field<Integer> ECHO_SKIN_ID = field("player_echoes.skin_id", Integer.class);
    private static final Field<Integer> ECHO_EQUIPPED_ROLE_ID = field("player_echoes.equipped_role_id", Integer.class);
    private static final Field<Short> ECHO_EQUIPPED_SLOT = field("player_echoes.equipped_slot", Short.class);
    private static final Field<Long> ECHO_PROPERTY_PLAYER_UID =
            field("player_echo_properties.player_uid", Long.class);
    private static final Field<Integer> ECHO_PROPERTY_ECHO_UID =
            field("player_echo_properties.echo_uid", Integer.class);
    private static final Field<String> ECHO_PROPERTY_KIND =
            field("player_echo_properties.property_kind", String.class);
    private static final Field<Short> ECHO_PROPERTY_SLOT =
            field("player_echo_properties.slot_index", Short.class);
    private static final Field<Integer> ECHO_PROPERTY_ID =
            field("player_echo_properties.property_id", Integer.class);
    private static final Field<Integer> ECHO_PROPERTY_VALUE =
            field("player_echo_properties.property_value", Integer.class);
    private static final Field<Long> MAP_MARK_PLAYER_UID = field("map_marks.player_uid", Long.class);
    private static final Field<Integer> MAP_MARK_ID = field("map_marks.mark_id", Integer.class);
    private static final Field<Integer> MAP_ID = field("map_marks.map_id", Integer.class);
    private static final Field<Integer> MAP_MARK_TYPE = field("map_marks.mark_type", Integer.class);
    private static final Field<Integer> MAP_CONFIG_ID = field("map_marks.config_id", Integer.class);
    private static final Field<Float> MAP_POSITION_X = field("map_marks.position_x", Float.class);
    private static final Field<Float> MAP_POSITION_Y = field("map_marks.position_y", Float.class);
    private static final Field<Float> MAP_POSITION_Z = field("map_marks.position_z", Float.class);
    private static final Field<Integer> MAP_IS_TRACE = field("map_marks.is_trace", Integer.class);
    private static final Field<Boolean> MAP_LOCKED = field("map_marks.locked", Boolean.class);
    private static final Field<Integer> MAP_STATE = field("map_marks.state", Integer.class);
    private static final Field<Long> MAP_TRACK_PLAYER_UID = field("map_tracking.player_uid", Long.class);
    private static final Field<Integer> MAP_TRACK_MARK_ID = field("map_tracking.mark_id", Integer.class);
    private static final Field<Long> QUEST_PLAYER_UID = field("quest_progress.player_uid", Long.class);
    private static final Field<Long> QUEST_ID = field("quest_progress.quest_id", Long.class);
    private static final Field<String> QUEST_STATUS = field("quest_progress.status", String.class);
    private static final Field<Long> QUEST_CURRENT_NODE_ID = field("quest_progress.current_node_id", Long.class);

    private final DSLContext database;
    private final AssetTransactionService assetTransactions;

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    public NativePlayerSnapshotService(DSLContext database, AssetTransactionService assetTransactions) {
        this.database = database;
        this.assetTransactions = assetTransactions;
    }

    PlayerSnapshot load(long uid) {
        Record player = database.select(
                        UID, DISPLAY_NAME, LEVEL, PLAYER_BASIC_ZON, INSTANCE_ID,
                        POSITION_X, POSITION_Y, POSITION_Z,
                        ROTATION_X, ROTATION_Y, ROTATION_Z,
                        SCENE_INSTANCE_RAW)
                .from(PLAYERS)
                .leftJoin(LAST_SCENES).on(SCENE_PLAYER_UID.eq(UID))
                .where(UID.eq(uid))
                .fetchOne();
        if (player == null) {
            throw new IllegalStateException("Player snapshot does not exist for UID " + uid);
        }

        Record formation = database.select(FORMATION_INDEX, CURRENT_ROLE_ID)
                .from(FORMATIONS)
                .where(FORMATION_PLAYER_UID.eq(uid).and(IS_CURRENT.isTrue()))
                .orderBy(FORMATION_INDEX)
                .limit(1)
                .fetchOne();
        short formationIndex = formation == null ? 0 : formation.get(FORMATION_INDEX);
        int currentRole = formation == null ? 0 : formation.get(CURRENT_ROLE_ID);
        List<FightRole> roles = database.select(
                                ASSET_ROLE_ID,
                                ENTITY_ID,
                                ON_STAGE_WITHOUT_CONTROL,
                                ROLE_LEVEL,
                                ROLE_EXPERIENCE,
                                ROLE_BREAKTHROUGH,
                                ROLE_FAVOR,
                                ROLE_SKIN_ID,
                                ROLE_LEGACY_ZON,
                                WEAPON_ITEM_ID,
                                WEAPON_BREACH)
                        .from(ROLES)
                        .leftJoin(FORMATION_SLOTS)
                        .on(SLOT_PLAYER_UID.eq(ROLE_PLAYER_UID)
                                .and(ROLE_ID.eq(ASSET_ROLE_ID))
                                .and(SLOT_FORMATION_INDEX.eq(formationIndex)))
                        .leftJoin(WEAPONS)
                        .on(WEAPON_PLAYER_UID.eq(ROLE_PLAYER_UID)
                                .and(WEAPON_UID.eq(EQUIPPED_WEAPON_UID)))
                        .where(ROLE_PLAYER_UID.eq(uid))
                        .orderBy(ASSET_ROLE_ID)
                        .fetch(record -> {
                            String zon = record.get(ROLE_LEGACY_ZON);
                            return new FightRole(
                                    record.get(ASSET_ROLE_ID),
                                    valueOr(record.get(ENTITY_ID), 0L),
                                    Boolean.TRUE.equals(record.get(ON_STAGE_WITHOUT_CONTROL)),
                                    valueOr(record.get(ROLE_LEVEL), 1),
                                    valueOr(record.get(ROLE_EXPERIENCE), 0L),
                                    valueOr(record.get(ROLE_BREAKTHROUGH), 0),
                                    valueOr(record.get(ROLE_FAVOR), 0),
                                    valueOr(record.get(ROLE_SKIN_ID), 0),
                                    valueOr(record.get(WEAPON_ITEM_ID), 0),
                                    valueOr(record.get(WEAPON_BREACH), 0),
                                    zonInteger(zon, "skill_branch", 0),
                                    zonPairs(zon, "skills"),
                                    zonIntegers(zon, "base_prop"),
                                    zonIntegers(zon, "add_prop"));
                        });
        List<Integer> teleporterIds = database.select(TELEPORTER_ID)
                .from(TELEPORTERS)
                .where(TELEPORTER_PLAYER_UID.eq(uid))
                .orderBy(TELEPORTER_ID)
                .fetch(TELEPORTER_ID);
        List<ItemStack> items = database.select(ITEM_ID, ITEM_QUANTITY)
                .from(ITEMS)
                .where(ITEM_PLAYER_UID.eq(uid).and(ITEM_QUANTITY.gt(0L)))
                .orderBy(ITEM_ID)
                .fetch(record -> new ItemStack(record.get(ITEM_ID), record.get(ITEM_QUANTITY)));
        List<Weapon> weapons = database.select(
                        WEAPON_UID,
                        WEAPON_ITEM_ID,
                        WEAPON_FUNCTION_VALUE,
                        WEAPON_LEVEL,
                        WEAPON_EXPERIENCE,
                        WEAPON_BREACH,
                        WEAPON_RESONANCE_LEVEL,
                        WEAPON_EQUIPPED_ROLE_ID)
                .from(WEAPONS)
                .where(WEAPON_PLAYER_UID.eq(uid))
                .orderBy(WEAPON_UID)
                .fetch(record -> new Weapon(
                        record.get(WEAPON_ITEM_ID),
                        record.get(WEAPON_UID),
                        valueOr(record.get(WEAPON_FUNCTION_VALUE), 0),
                        valueOr(record.get(WEAPON_LEVEL), 1),
                        valueOr(record.get(WEAPON_EXPERIENCE), 0L),
                        valueOr(record.get(WEAPON_BREACH), 0),
                        valueOr(record.get(WEAPON_RESONANCE_LEVEL), 1),
                        valueOr(record.get(WEAPON_EQUIPPED_ROLE_ID), 0)));
        List<EchoProperty> echoProperties = database.select(
                        ECHO_PROPERTY_ECHO_UID,
                        ECHO_PROPERTY_KIND,
                        ECHO_PROPERTY_SLOT,
                        ECHO_PROPERTY_ID,
                        ECHO_PROPERTY_VALUE)
                .from(ECHO_PROPERTIES)
                .where(ECHO_PROPERTY_PLAYER_UID.eq(uid))
                .orderBy(ECHO_PROPERTY_ECHO_UID, ECHO_PROPERTY_KIND, ECHO_PROPERTY_SLOT)
                .fetch(record -> new EchoProperty(
                        record.get(ECHO_PROPERTY_ECHO_UID),
                        record.get(ECHO_PROPERTY_KIND),
                        record.get(ECHO_PROPERTY_ID),
                        record.get(ECHO_PROPERTY_VALUE)));
        List<Echo> echoes = database.select(
                        ECHO_UID,
                        ECHO_ITEM_ID,
                        ECHO_FUNCTION_VALUE,
                        ECHO_LEVEL,
                        ECHO_EXPERIENCE,
                        ECHO_FETTER_GROUP_ID,
                        ECHO_SKIN_ID,
                        ECHO_EQUIPPED_ROLE_ID,
                        ECHO_EQUIPPED_SLOT)
                .from(ECHOES)
                .where(ECHO_PLAYER_UID.eq(uid))
                .orderBy(ECHO_UID)
                .fetch(record -> new Echo(
                        record.get(ECHO_ITEM_ID),
                        record.get(ECHO_UID),
                        valueOr(record.get(ECHO_FUNCTION_VALUE), 0),
                        valueOr(record.get(ECHO_LEVEL), 0),
                        valueOr(record.get(ECHO_EXPERIENCE), 0L),
                        valueOr(record.get(ECHO_FETTER_GROUP_ID), 0),
                        valueOr(record.get(ECHO_SKIN_ID), 0),
                        valueOr(record.get(ECHO_EQUIPPED_ROLE_ID), 0),
                        valueOr(record.get(ECHO_EQUIPPED_SLOT), (short) -1),
                        echoProperties.stream()
                                .filter(property -> property.echoUid() == record.get(ECHO_UID))
                                .toList()));
        List<MapMark> mapMarks = database.select(
                        MAP_MARK_ID,
                        MAP_ID,
                        MAP_MARK_TYPE,
                        MAP_CONFIG_ID,
                        MAP_POSITION_X,
                        MAP_POSITION_Y,
                        MAP_POSITION_Z,
                        MAP_IS_TRACE,
                        MAP_LOCKED,
                        MAP_STATE)
                .from(MAP_MARKS)
                .where(MAP_MARK_PLAYER_UID.eq(uid))
                .orderBy(MAP_MARK_ID)
                .fetch(record -> new MapMark(
                        record.get(MAP_MARK_ID),
                        record.get(MAP_ID),
                        record.get(MAP_MARK_TYPE),
                        record.get(MAP_CONFIG_ID),
                        record.get(MAP_POSITION_X),
                        record.get(MAP_POSITION_Y),
                        record.get(MAP_POSITION_Z),
                        record.get(MAP_IS_TRACE),
                        Boolean.TRUE.equals(record.get(MAP_LOCKED)),
                        record.get(MAP_STATE)));
        List<Integer> trackedMarks = database.select(MAP_TRACK_MARK_ID)
                .from(MAP_TRACKING)
                .where(MAP_TRACK_PLAYER_UID.eq(uid))
                .orderBy(MAP_TRACK_MARK_ID)
                .fetch(MAP_TRACK_MARK_ID);

        int instanceId = valueOr(player.get(INSTANCE_ID), DEFAULT_INSTANCE_ID);
        Double storedX = player.get(POSITION_X);
        Double storedY = player.get(POSITION_Y);
        Double storedZ = player.get(POSITION_Z);
        boolean missingOrInvalidPosition = storedX == null || storedY == null || storedZ == null
                || !Double.isFinite(storedX) || !Double.isFinite(storedY) || !Double.isFinite(storedZ)
                || (instanceId == DEFAULT_INSTANCE_ID && storedX == 0.0 && storedY == 0.0 && storedZ == 0.0);

        return new PlayerSnapshot(
                uid,
                player.get(DISPLAY_NAME),
                valueOr(player.get(LEVEL), 1),
                zonInteger(player.get(PLAYER_BASIC_ZON), "sex", 0),
                zonInteger(player.get(PLAYER_BASIC_ZON), "selected_main_role_id", 0),
                instanceId,
                missingOrInvalidPosition ? DEFAULT_POSITION_X : storedX,
                missingOrInvalidPosition ? DEFAULT_POSITION_Y : storedY,
                missingOrInvalidPosition ? DEFAULT_POSITION_Z : storedZ,
                valueOr(player.get(ROTATION_X), 0.0),
                valueOr(player.get(ROTATION_Y), missingOrInvalidPosition ? DEFAULT_YAW : 0.0),
                valueOr(player.get(ROTATION_Z), 0.0),
                player.get(SCENE_INSTANCE_RAW),
                formationIndex,
                currentRole,
                roles,
                teleporterIds,
                items,
                weapons,
                echoes,
                mapMarks,
                trackedMarks);
    }

    List<QuestSnapshot> loadQuests(long uid) {
        return database.select(QUEST_ID, QUEST_STATUS, QUEST_CURRENT_NODE_ID)
                .from(QUESTS)
                .where(QUEST_PLAYER_UID.eq(uid))
                .orderBy(QUEST_ID)
                .fetch(record -> new QuestSnapshot(
                        record.get(QUEST_ID),
                        record.get(QUEST_STATUS),
                        valueOr(record.get(QUEST_CURRENT_NODE_ID), 1L)));
    }

    PlayerSnapshot persistTransform(PlayerSnapshot snapshot) {
        String patchedScene = patchSceneTransform(snapshot);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        var update = database.update(LAST_SCENES)
                .set(UPDATE_POSITION_X, snapshot.x())
                .set(UPDATE_POSITION_Y, snapshot.y())
                .set(UPDATE_POSITION_Z, snapshot.z())
                .set(UPDATE_ROTATION_X, snapshot.pitch())
                .set(UPDATE_ROTATION_Y, snapshot.yaw())
                .set(UPDATE_ROTATION_Z, snapshot.roll())
                .set(UPDATE_SCENE_UPDATED_AT, now);
        if (patchedScene != null) {
            update.set(UPDATE_SCENE_INSTANCE_RAW, patchedScene)
                    .set(UPDATE_SCENE_INSTANCE_SOURCE_AT, now);
        }
        update.where(SCENE_PLAYER_UID.eq(snapshot.uid())).execute();
        return snapshot.withSceneInstanceRaw(patchedScene);
    }

    PlayerSnapshot persistTeleport(PlayerSnapshot snapshot) {
        String patchedScene = patchSceneTransform(snapshot);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        var update = database.update(LAST_SCENES)
                .set(UPDATE_INSTANCE_ID, snapshot.instanceId())
                .set(UPDATE_POSITION_X, snapshot.x())
                .set(UPDATE_POSITION_Y, snapshot.y())
                .set(UPDATE_POSITION_Z, snapshot.z())
                .set(UPDATE_ROTATION_X, snapshot.pitch())
                .set(UPDATE_ROTATION_Y, snapshot.yaw())
                .set(UPDATE_ROTATION_Z, snapshot.roll())
                .set(UPDATE_SCENE_UPDATED_AT, now);
        if (patchedScene != null) {
            update.set(UPDATE_SCENE_INSTANCE_RAW, patchedScene)
                    .set(UPDATE_SCENE_INSTANCE_SOURCE_AT, now);
        }
        update.where(SCENE_PLAYER_UID.eq(snapshot.uid())).execute();
        return snapshot.withSceneInstanceRaw(patchedScene);
    }

    void unlockTeleporter(long uid, int teleporterId) {
        database.insertInto(TELEPORTERS)
                .columns(INSERT_TELEPORTER_PLAYER_UID, INSERT_TELEPORTER_ID)
                .values(uid, teleporterId)
                .onConflict(INSERT_TELEPORTER_PLAYER_UID, INSERT_TELEPORTER_ID)
                .doNothing()
                .execute();
    }

    void updateCurrentRole(long uid, short formationIndex, int roleId) {
        assetTransactions.switchCurrentRole(uid, formationIndex, roleId);
    }

    void updateFormations(long uid, List<AssetTransactionService.FormationChange> changes) {
        assetTransactions.updateNativeFormations(uid, changes);
    }

    void trackMapMark(long uid, int markId) {
        database.insertInto(MAP_TRACKING)
                .columns(INSERT_TRACK_PLAYER_UID, INSERT_TRACK_MARK_ID)
                .values(uid, markId)
                .onConflict(INSERT_TRACK_PLAYER_UID, INSERT_TRACK_MARK_ID)
                .doNothing()
                .execute();
    }

    void untrackMapMark(long uid, int markId) {
        database.deleteFrom(MAP_TRACKING)
                .where(MAP_TRACK_PLAYER_UID.eq(uid).and(MAP_TRACK_MARK_ID.eq(markId)))
                .execute();
    }

    void addMapMark(long uid, MapMark mark) {
        database.insertInto(MAP_MARKS)
                .columns(
                        INSERT_MARK_PLAYER_UID,
                        INSERT_MARK_ID,
                        INSERT_MARK_MAP_ID,
                        INSERT_MARK_TYPE,
                        INSERT_MARK_CONFIG_ID,
                        INSERT_MARK_X,
                        INSERT_MARK_Y,
                        INSERT_MARK_Z,
                        INSERT_MARK_IS_TRACE,
                        INSERT_MARK_LOCKED,
                        INSERT_MARK_STATE)
                .values(
                        uid,
                        mark.markId(),
                        mark.mapId(),
                        mark.markType(),
                        mark.configId(),
                        mark.x(),
                        mark.y(),
                        mark.z(),
                        mark.isTrace(),
                        mark.locked(),
                        mark.state())
                .onConflict(INSERT_MARK_PLAYER_UID, INSERT_MARK_ID)
                .doUpdate()
                .set(INSERT_MARK_MAP_ID, mark.mapId())
                .set(INSERT_MARK_TYPE, mark.markType())
                .set(INSERT_MARK_CONFIG_ID, mark.configId())
                .set(INSERT_MARK_X, mark.x())
                .set(INSERT_MARK_Y, mark.y())
                .set(INSERT_MARK_Z, mark.z())
                .set(INSERT_MARK_IS_TRACE, mark.isTrace())
                .set(INSERT_MARK_LOCKED, mark.locked())
                .set(INSERT_MARK_STATE, mark.state())
                .execute();
    }

    void removeMapMark(long uid, int markId) {
        untrackMapMark(uid, markId);
        database.deleteFrom(MAP_MARKS)
                .where(MAP_MARK_PLAYER_UID.eq(uid).and(MAP_MARK_ID.eq(markId)))
                .execute();
    }

    private static <T> T valueOr(T value, T fallback) {
        return value == null ? fallback : value;
    }

    private static int zonInteger(String zon, String fieldName, int fallback) {
        if (zon == null) {
            return fallback;
        }
        Matcher matcher = Pattern.compile(
                "\\." + Pattern.quote(fieldName) + "\\s*=\\s*(-?\\d+)").matcher(zon);
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : fallback;
    }

    private static List<Integer> zonIntegers(String zon, String fieldName) {
        String array = zonArray(zon, fieldName);
        if (array == null) {
            return List.of();
        }
        List<Integer> values = new ArrayList<>();
        Matcher matcher = Pattern.compile("-?\\d+").matcher(array);
        while (matcher.find()) {
            values.add(Integer.parseInt(matcher.group()));
        }
        return List.copyOf(values);
    }

    private static List<SkillLevel> zonPairs(String zon, String fieldName) {
        String array = zonArray(zon, fieldName);
        if (array == null) {
            return List.of();
        }
        List<SkillLevel> values = new ArrayList<>();
        Matcher matcher = Pattern.compile("\\.\\{\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*\\}").matcher(array);
        while (matcher.find()) {
            values.add(new SkillLevel(
                    Integer.parseInt(matcher.group(1)),
                    Integer.parseInt(matcher.group(2))));
        }
        return List.copyOf(values);
    }

    private static String zonArray(String zon, String fieldName) {
        if (zon == null) {
            return null;
        }
        int field = zon.indexOf("." + fieldName);
        int start = field < 0 ? -1 : zon.indexOf(".{", field);
        if (start < 0) {
            return null;
        }
        int depth = 0;
        for (int position = start; position < zon.length(); position++) {
            char current = zon.charAt(position);
            if (current == '{') {
                depth++;
            } else if (current == '}' && --depth == 0) {
                return zon.substring(start + 2, position);
            }
        }
        return null;
    }

    private static String patchSceneTransform(PlayerSnapshot snapshot) {
        String raw = snapshot.sceneInstanceRaw();
        if (raw == null) {
            return null;
        }
        String number = "[-+]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][-+]?\\d+)?";
        Pattern playerTransform = Pattern.compile(
                "(?s)(\\.id\\s*=\\s*" + snapshot.uid()
                        + "\\s*,.*?\\.location\\s*=\\s*\\.\\{)\\s*"
                        + number + "\\s*,\\s*" + number + "\\s*,\\s*" + number
                        + "(\\s*,?\\s*}\\s*,\\s*\\.rotation\\s*=\\s*\\.\\{)\\s*"
                        + number + "\\s*,\\s*" + number + "\\s*,\\s*" + number);
        Matcher matcher = playerTransform.matcher(raw);
        if (!matcher.find()) {
            return raw;
        }
        String replacement = matcher.group(1)
                + "\n            " + snapshot.x() + ",\n            " + snapshot.y() + ",\n            " + snapshot.z() + ","
                + matcher.group(2)
                // Zig stores SceneInstance.Player.rotation as Roll, Pitch, Yaw.
                + "\n            " + snapshot.roll() + ",\n            " + snapshot.pitch() + ",\n            " + snapshot.yaw();
        return matcher.replaceFirst(Matcher.quoteReplacement(replacement));
    }

    record PlayerSnapshot(
            long uid,
            String displayName,
            int level,
            int gender,
            int selectedMainRoleId,
            int instanceId,
            double x,
            double y,
            double z,
            double pitch,
            double yaw,
            double roll,
            String sceneInstanceRaw,
            short formationIndex,
            int currentRole,
            List<FightRole> roles,
            List<Integer> teleporterIds,
            List<ItemStack> items,
            List<Weapon> weapons,
            List<Echo> echoes,
            List<MapMark> mapMarks,
            List<Integer> trackedMarks) {

        PlayerSnapshot withTransform(
                double nextX,
                double nextY,
                double nextZ,
                double nextPitch,
                double nextYaw,
                double nextRoll) {
            return new PlayerSnapshot(
                    uid,
                    displayName,
                    level,
                    gender,
                    selectedMainRoleId,
                    instanceId,
                    nextX,
                    nextY,
                    nextZ,
                    nextPitch,
                    nextYaw,
                    nextRoll,
                    sceneInstanceRaw,
                    formationIndex,
                    currentRole,
                    roles,
                    teleporterIds,
                    items,
                    weapons,
                    echoes,
                    mapMarks,
                    trackedMarks);
        }

        PlayerSnapshot withTeleport(
                int nextInstanceId,
                double nextX,
                double nextY,
                double nextZ) {
            return new PlayerSnapshot(
                    uid,
                    displayName,
                    level,
                    gender,
                    selectedMainRoleId,
                    nextInstanceId,
                    nextX,
                    nextY,
                    nextZ,
                    pitch,
                    yaw,
                    roll,
                    sceneInstanceRaw,
                    formationIndex,
                    currentRole,
                    roles,
                    teleporterIds,
                    items,
                    weapons,
                    echoes,
                    mapMarks,
                    trackedMarks);
        }

        PlayerSnapshot withSceneInstanceRaw(String nextSceneInstanceRaw) {
            return new PlayerSnapshot(
                    uid,
                    displayName,
                    level,
                    gender,
                    selectedMainRoleId,
                    instanceId,
                    x,
                    y,
                    z,
                    pitch,
                    yaw,
                    roll,
                    nextSceneInstanceRaw,
                    formationIndex,
                    currentRole,
                    roles,
                    teleporterIds,
                    items,
                    weapons,
                    echoes,
                    mapMarks,
                    trackedMarks);
        }

        PlayerSnapshot withCurrentRole(int nextCurrentRole) {
            return new PlayerSnapshot(
                    uid,
                    displayName,
                    level,
                    gender,
                    selectedMainRoleId,
                    instanceId,
                    x,
                    y,
                    z,
                    pitch,
                    yaw,
                    roll,
                    sceneInstanceRaw,
                    formationIndex,
                    nextCurrentRole,
                    roles,
                    teleporterIds,
                    items,
                    weapons,
                    echoes,
                    mapMarks,
                    trackedMarks);
        }
    }

    record QuestSnapshot(long questId, String status, long currentNodeId) {

        boolean completed() {
            return "COMPLETED".equals(status);
        }

        boolean active() {
            return "ACTIVE".equals(status);
        }

        int protocolStatus() {
            return switch (status) {
                case "ACTIVE" -> 2;
                case "COMPLETED" -> 3;
                case "FAILED" -> 4;
                default -> 0;
            };
        }
    }

    record FightRole(
            int roleId,
            long entityId,
            boolean onStageWithoutControl,
            int level,
            long experience,
            int breakthrough,
            int favor,
            int skinId,
            int weaponId,
            int weaponBreach,
            int skillBranch,
            List<SkillLevel> skills,
            List<Integer> baseProps,
            List<Integer> addProps) {
    }

    record SkillLevel(int skillId, int level) {
    }

    record ItemStack(int itemId, long quantity) {
    }

    record Weapon(
            int itemId,
            int weaponUid,
            int functionValue,
            int level,
            long experience,
            int breach,
            int resonanceLevel,
            int equippedRoleId) {
    }

    record Echo(
            int itemId,
            int echoUid,
            int functionValue,
            int level,
            long experience,
            int fetterGroupId,
            int skinId,
            int equippedRoleId,
            short equippedSlot,
            List<EchoProperty> properties) {
    }

    record EchoProperty(int echoUid, String kind, int propertyId, int value) {
    }

    record MapMark(
            int markId,
            int mapId,
            int markType,
            int configId,
            float x,
            float y,
            float z,
            int isTrace,
            boolean locked,
            int state) {
    }
}
