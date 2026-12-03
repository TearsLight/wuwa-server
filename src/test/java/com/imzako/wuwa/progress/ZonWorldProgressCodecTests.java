package com.imzako.wuwa.progress;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ZonWorldProgressCodecTests {

    @Test
    void parsesOpeningQuestCompletion() {
        var state = ZonWorldProgressCodec.parseQuest("""
                .{
                    .quest_id = 139000025,
                    .state = 3,
                    .current_node_id = 2,
                    .reward_id = 20110,
                    .completion_trigger = 1,
                    .last_teleporter_id = 10010,
                    .last_flow_inc_id = 0,
                    .completed_at_ms = 1773370800000,
                }
                """);

        assertThat(state.completed()).isTrue();
        assertThat(state.questId()).isEqualTo(139000025L);
        assertThat(state.rewardId()).isEqualTo(20110);
        assertThat(state.lastTeleporterId()).isEqualTo(10010);
    }

    @Test
    void parsesGuideLifecycle() {
        var state = ZonWorldProgressCodec.parseGuide(
                ".{ .triggered_groups = .{ 10128, 10139 }, .finished_groups = .{ 10128 } }");

        assertThat(state.triggeredGroups()).containsExactly(10128, 10139);
        assertThat(state.finishedGroups()).containsExactly(10128);
    }

    @Test
    void parsesMapMarksTrackingAndTeleporters() {
        String raw = ".{ .custom_marks = .{ .{ .id = 1000000, .x = 1.5, .y = -2, .z = 3, "
                + ".is_trace = 1, .mark_type = 2, .map_id = 8, .config_id = 9, .locked = false, .state = 0 } }, "
                + ".tracked_mark_ids = .{ 1000000 }, .unlocked_teleporter_ids = .{ 12, 13 }, "
                + ".next_custom_mark_id = 1000001 }";

        var state = ZonWorldProgressCodec.parseMap(raw);

        assertThat(state.marks()).singleElement().satisfies(mark -> {
            assertThat(mark.id()).isEqualTo(1000000);
            assertThat(mark.x()).isEqualTo(1.5f);
            assertThat(mark.mapId()).isEqualTo(8);
        });
        assertThat(state.trackedMarkIds()).containsExactly(1000000);
        assertThat(state.unlockedTeleporterIds()).containsExactly(12, 13);
    }

    @Test
    void parsesCompletedFlow() {
        var state = ZonWorldProgressCodec.parseFlow(77,
                ".{ .flow_inc_id = 77, .completed = true, .last_action_id = 4, "
                        + ".is_skip = true, .client_error = false, .updated_at_ms = 1234 }");

        assertThat(state.flowIncId()).isEqualTo(77);
        assertThat(state.completed()).isTrue();
        assertThat(state.skipped()).isTrue();
    }
}
