ALTER TABLE player_progress_state
    ADD COLUMN legacy_quest TEXT,
    ADD COLUMN quest_source_updated_at TIMESTAMPTZ;

ALTER TABLE quest_progress
    ADD COLUMN reward_id INTEGER,
    ADD COLUMN reward_claimed_at TIMESTAMPTZ;

CREATE TABLE quest_reward_grants (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    quest_id BIGINT NOT NULL,
    reward_id INTEGER NOT NULL,
    reward_summary JSONB NOT NULL,
    granted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, quest_id),
    FOREIGN KEY (player_uid, quest_id)
        REFERENCES quest_progress(player_uid, quest_id) ON DELETE CASCADE
);

UPDATE player_progress_state
SET legacy_quest = '.{
    .quest_id = 139000025,
    .state = 2,
    .current_node_id = 1,
    .reward_id = 20110,
    .completion_trigger = 0,
    .last_teleporter_id = 0,
    .last_flow_inc_id = 0,
    .completed_at_ms = 0,
}
',
    quest_source_updated_at = CURRENT_TIMESTAMP
WHERE legacy_quest IS NULL;

INSERT INTO quest_progress (
    player_uid, quest_id, status, current_node_id, progress,
    reward_id, started_at, updated_at)
SELECT uid, 139000025, 'ACTIVE', 1,
       '{"trigger":"WAITING_FOR_TELEPORT_OR_FLOW"}'::JSONB,
       20110, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM players
ON CONFLICT (player_uid, quest_id) DO NOTHING;

INSERT INTO quest_node_progress (player_uid, quest_id, node_id, status, progress)
SELECT uid, 139000025, 1, 'ACTIVE', '{"target":1,"current":0}'::JSONB
FROM players
ON CONFLICT (player_uid, quest_id, node_id) DO NOTHING;

COMMENT ON TABLE quest_reward_grants IS 'Idempotency ledger for transactionally granted quest reward packages';
