package com.imzako.wuwa.progress;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

import java.time.OffsetDateTime;
import java.util.List;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.JSONB;
import org.jooq.Record;
import org.jooq.Table;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.imzako.wuwa.assets.AssetException;

@Service
public class ProgressQueryService {

    private static final Table<?> PROGRESS_STATE = table("player_progress_state");
    private static final Table<?> LAST_SCENE = table("player_last_scene");
    private static final Table<?> QUESTS = table("quest_progress");
    private static final Table<?> GUIDES = table("guide_progress");
    private static final Table<?> FLOWS = table("flow_progress");
    private static final Table<?> MAP_MARKS = table("map_marks");
    private static final Table<?> MAP_TRACKING = table("map_tracking");
    private static final Table<?> TELEPORTERS = table("teleporter_progress");
    private static final Table<?> QUEST_REWARDS = table("quest_reward_grants");

    private static final Field<Long> PLAYER_UID = field("player_uid", Long.class);
    private static final Field<Long> PROGRESS_REVISION = field("progress_revision", Long.class);
    private static final Field<OffsetDateTime> LAST_IMPORTED_AT = field("last_imported_at", OffsetDateTime.class);
    private static final Field<Integer> INSTANCE_ID = field("instance_id", Integer.class);
    private static final Field<Double> POSITION_X = field("position_x", Double.class);
    private static final Field<Double> POSITION_Y = field("position_y", Double.class);
    private static final Field<Double> POSITION_Z = field("position_z", Double.class);
    private static final Field<Long> QUEST_ID = field("quest_id", Long.class);
    private static final Field<String> STATUS = field("status", String.class);
    private static final Field<Long> CURRENT_NODE_ID = field("current_node_id", Long.class);
    private static final Field<Integer> REWARD_ID = field("reward_id", Integer.class);
    private static final Field<OffsetDateTime> REWARD_CLAIMED_AT = field("reward_claimed_at", OffsetDateTime.class);
    private static final Field<JSONB> REWARD_SUMMARY = field("reward_summary", JSONB.class);
    private static final Field<OffsetDateTime> GRANTED_AT = field("granted_at", OffsetDateTime.class);
    private static final Field<Integer> GUIDE_GROUP_ID = field("guide_group_id", Integer.class);
    private static final Field<Long> FLOW_INC_ID = field("flow_inc_id", Long.class);
    private static final Field<Integer> LAST_ACTION_ID = field("last_action_id", Integer.class);
    private static final Field<Boolean> IS_SKIPPED = field("is_skipped", Boolean.class);
    private static final Field<Boolean> CLIENT_ERROR = field("client_error", Boolean.class);
    private static final Field<Integer> MARK_ID = field("mark_id", Integer.class);
    private static final Field<Integer> MAP_ID = field("map_id", Integer.class);
    private static final Field<Integer> MARK_TYPE = field("mark_type", Integer.class);
    private static final Field<Float> POSITION_X_FLOAT = field("position_x", Float.class);
    private static final Field<Float> POSITION_Y_FLOAT = field("position_y", Float.class);
    private static final Field<Float> POSITION_Z_FLOAT = field("position_z", Float.class);
    private static final Field<Integer> TELEPORTER_ID = field("teleporter_id", Integer.class);

    private final DSLContext database;
    private final QuestStaticData questStaticData;

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    public ProgressQueryService(DSLContext database, QuestStaticData questStaticData) {
        this.database = database;
        this.questStaticData = questStaticData;
    }

    public ProgressSnapshot snapshot(long uid) {
        Record state = database.select(PROGRESS_REVISION, LAST_IMPORTED_AT)
                .from(PROGRESS_STATE)
                .where(PLAYER_UID.eq(uid))
                .fetchOne();
        if (state == null) {
            throw new AssetException(HttpStatus.CONFLICT, "PROGRESS_NOT_IMPORTED", "玩家世界进度尚未导入");
        }
        Record scene = database.select(INSTANCE_ID, POSITION_X, POSITION_Y, POSITION_Z)
                .from(LAST_SCENE)
                .where(PLAYER_UID.eq(uid))
                .fetchOne();
        List<QuestSummary> quests = database.select(
                        QUEST_ID, STATUS, CURRENT_NODE_ID, REWARD_ID, REWARD_CLAIMED_AT)
                .from(QUESTS)
                .where(PLAYER_UID.eq(uid))
                .orderBy(QUEST_ID)
                .fetch(record -> {
                    long questId = record.get(QUEST_ID);
                    QuestStaticData.QuestDefinition definition = questStaticData.quest(questId);
                    return new QuestSummary(
                            questId,
                            definition == null ? "Quest " + questId : definition.name(),
                            record.get(STATUS),
                            record.get(CURRENT_NODE_ID),
                            record.get(REWARD_ID),
                            record.get(REWARD_CLAIMED_AT));
                });
        List<QuestRewardSummary> questRewards = database.select(
                        QUEST_ID, REWARD_ID, REWARD_SUMMARY, GRANTED_AT)
                .from(QUEST_REWARDS)
                .where(PLAYER_UID.eq(uid))
                .orderBy(GRANTED_AT.desc())
                .fetch(record -> new QuestRewardSummary(
                        record.get(QUEST_ID),
                        record.get(REWARD_ID),
                        record.get(REWARD_SUMMARY).data(),
                        record.get(GRANTED_AT)));
        List<GuideSummary> guides = database.select(GUIDE_GROUP_ID, STATUS)
                .from(GUIDES)
                .where(PLAYER_UID.eq(uid))
                .orderBy(GUIDE_GROUP_ID)
                .fetch(record -> new GuideSummary(record.get(GUIDE_GROUP_ID), record.get(STATUS)));
        List<FlowSummary> flows = database.select(
                        FLOW_INC_ID, STATUS, LAST_ACTION_ID, IS_SKIPPED, CLIENT_ERROR)
                .from(FLOWS)
                .where(PLAYER_UID.eq(uid))
                .orderBy(FLOW_INC_ID.desc())
                .limit(30)
                .fetch(record -> new FlowSummary(
                        record.get(FLOW_INC_ID), record.get(STATUS), record.get(LAST_ACTION_ID),
                        record.get(IS_SKIPPED), record.get(CLIENT_ERROR)));
        List<MapMarkSummary> marks = database.select(
                        MARK_ID, MAP_ID, MARK_TYPE, POSITION_X_FLOAT, POSITION_Y_FLOAT, POSITION_Z_FLOAT)
                .from(MAP_MARKS)
                .where(PLAYER_UID.eq(uid))
                .orderBy(MARK_ID)
                .fetch(record -> new MapMarkSummary(
                        record.get(MARK_ID), record.get(MAP_ID), record.get(MARK_TYPE),
                        record.get(POSITION_X_FLOAT), record.get(POSITION_Y_FLOAT), record.get(POSITION_Z_FLOAT)));
        List<Integer> trackedMarks = database.select(MARK_ID)
                .from(MAP_TRACKING)
                .where(PLAYER_UID.eq(uid))
                .orderBy(MARK_ID)
                .fetch(MARK_ID);
        List<Integer> teleporters = database.select(TELEPORTER_ID)
                .from(TELEPORTERS)
                .where(PLAYER_UID.eq(uid))
                .orderBy(TELEPORTER_ID)
                .fetch(TELEPORTER_ID);

        return new ProgressSnapshot(
                uid,
                state.get(PROGRESS_REVISION),
                state.get(LAST_IMPORTED_AT),
                scene == null ? null : new LastSceneSummary(
                        scene.get(INSTANCE_ID), scene.get(POSITION_X), scene.get(POSITION_Y), scene.get(POSITION_Z)),
                quests,
                questRewards,
                guides,
                flows,
                marks,
                trackedMarks,
                teleporters);
    }

    public record ProgressSnapshot(
            long uid,
            long revision,
            OffsetDateTime lastImportedAt,
            LastSceneSummary lastScene,
            List<QuestSummary> quests,
            List<QuestRewardSummary> questRewards,
            List<GuideSummary> guides,
            List<FlowSummary> flows,
            List<MapMarkSummary> mapMarks,
            List<Integer> trackedMarkIds,
            List<Integer> teleporterIds) {
    }

    public record LastSceneSummary(int instanceId, Double x, Double y, Double z) {
    }

    public record QuestSummary(
            long questId,
            String name,
            String status,
            Long currentNodeId,
            Integer rewardId,
            OffsetDateTime rewardClaimedAt) {
    }

    public record QuestRewardSummary(
            long questId,
            int rewardId,
            String rewards,
            OffsetDateTime grantedAt) {
    }

    public record GuideSummary(int groupId, String status) {
    }

    public record FlowSummary(long flowIncId, String status, int lastActionId, boolean skipped, boolean clientError) {
    }

    public record MapMarkSummary(int markId, int mapId, int markType, float x, float y, float z) {
    }
}
