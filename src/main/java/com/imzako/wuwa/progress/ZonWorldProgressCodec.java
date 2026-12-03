package com.imzako.wuwa.progress;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ZonWorldProgressCodec {

    private static final Pattern CUSTOM_MARK = Pattern.compile(
            "\\.\\{(?=[^{}]*\\.id\\s*=)(?=[^{}]*\\.x\\s*=)([^{}]*)\\}", Pattern.DOTALL);

    private ZonWorldProgressCodec() {
    }

    static GuideState parseGuide(String raw) {
        return new GuideState(
                integerArray(raw, "triggered_groups"),
                integerArray(raw, "finished_groups"));
    }

    static MapState parseMap(String raw) {
        List<MapMark> marks = new ArrayList<>();
        if (raw != null) {
            Matcher matcher = CUSTOM_MARK.matcher(raw);
            while (matcher.find()) {
                String entry = matcher.group(1);
                marks.add(new MapMark(
                        integer(entry, "id", 0),
                        decimal(entry, "x", 0),
                        decimal(entry, "y", 0),
                        decimal(entry, "z", 0),
                        integer(entry, "is_trace", 0),
                        integer(entry, "mark_type", 0),
                        integer(entry, "map_id", 0),
                        integer(entry, "config_id", 0),
                        bool(entry, "locked", false),
                        integer(entry, "state", 0)));
            }
        }
        return new MapState(
                List.copyOf(marks),
                integerArray(raw, "tracked_mark_ids"),
                integerArray(raw, "unlocked_teleporter_ids"));
    }

    static FlowState parseFlow(long flowIncId, String raw) {
        return new FlowState(
                longInteger(raw, "flow_inc_id", flowIncId),
                bool(raw, "completed", false),
                integer(raw, "last_action_id", 0),
                bool(raw, "is_skip", false),
                bool(raw, "client_error", false),
                longInteger(raw, "updated_at_ms", 0),
                raw);
    }

    static QuestState parseQuest(String raw) {
        return new QuestState(
                longInteger(raw, "quest_id", 139000025L),
                integer(raw, "state", 2),
                longInteger(raw, "current_node_id", 1L),
                integer(raw, "reward_id", 20110),
                integer(raw, "completion_trigger", 0),
                integer(raw, "last_teleporter_id", 0),
                longInteger(raw, "last_flow_inc_id", 0L),
                longInteger(raw, "completed_at_ms", 0L),
                raw);
    }

    private static List<Integer> integerArray(String raw, String field) {
        if (raw == null) {
            return List.of();
        }
        Matcher array = Pattern.compile("\\." + Pattern.quote(field) + "\\s*=\\s*\\.\\{([^}]*)}", Pattern.DOTALL)
                .matcher(raw);
        if (!array.find()) {
            return List.of();
        }
        Matcher values = Pattern.compile("-?\\d+").matcher(array.group(1));
        LinkedHashSet<Integer> result = new LinkedHashSet<>();
        while (values.find()) {
            int value = Integer.parseInt(values.group());
            if (value > 0) {
                result.add(value);
            }
        }
        return List.copyOf(result);
    }

    private static int integer(String raw, String field, int fallback) {
        return Math.toIntExact(longInteger(raw, field, fallback));
    }

    private static long longInteger(String raw, String field, long fallback) {
        if (raw == null) {
            return fallback;
        }
        Matcher matcher = Pattern.compile("\\." + Pattern.quote(field) + "\\s*=\\s*(-?\\d+)").matcher(raw);
        return matcher.find() ? Long.parseLong(matcher.group(1)) : fallback;
    }

    private static float decimal(String raw, String field, float fallback) {
        if (raw == null) {
            return fallback;
        }
        Matcher matcher = Pattern.compile(
                "\\." + Pattern.quote(field) + "\\s*=\\s*([-+]?\\d+(?:\\.\\d+)?(?:[eE][-+]?\\d+)?)")
                .matcher(raw);
        return matcher.find() ? Float.parseFloat(matcher.group(1)) : fallback;
    }

    private static boolean bool(String raw, String field, boolean fallback) {
        if (raw == null) {
            return fallback;
        }
        Matcher matcher = Pattern.compile("\\." + Pattern.quote(field) + "\\s*=\\s*(true|false)").matcher(raw);
        return matcher.find() ? Boolean.parseBoolean(matcher.group(1)) : fallback;
    }

    record GuideState(List<Integer> triggeredGroups, List<Integer> finishedGroups) {
    }

    record MapState(List<MapMark> marks, List<Integer> trackedMarkIds, List<Integer> unlockedTeleporterIds) {
    }

    record MapMark(
            int id,
            float x,
            float y,
            float z,
            int isTrace,
            int markType,
            int mapId,
            int configId,
            boolean locked,
            int state) {
    }

    record FlowState(
            long flowIncId,
            boolean completed,
            int lastActionId,
            boolean skipped,
            boolean clientError,
            long updatedAtMs,
            String raw) {
    }

    record QuestState(
            long questId,
            int state,
            long currentNodeId,
            int rewardId,
            int completionTrigger,
            int lastTeleporterId,
            long lastFlowIncId,
            long completedAtMs,
            String raw) {

        boolean completed() {
            return state == 3;
        }
    }
}
