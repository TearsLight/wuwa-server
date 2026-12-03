CREATE TABLE player_progress_state (
    player_uid BIGINT PRIMARY KEY REFERENCES players(uid) ON DELETE CASCADE,
    legacy_guide TEXT,
    legacy_map TEXT,
    guide_source_updated_at TIMESTAMPTZ,
    map_source_updated_at TIMESTAMPTZ,
    progress_revision BIGINT NOT NULL DEFAULT 0,
    last_imported_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE quest_progress (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    quest_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('LOCKED', 'ACTIVE', 'COMPLETED', 'FAILED')),
    current_node_id BIGINT,
    progress JSONB NOT NULL DEFAULT '{}'::JSONB,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, quest_id)
);

CREATE TABLE quest_node_progress (
    player_uid BIGINT NOT NULL,
    quest_id BIGINT NOT NULL,
    node_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('LOCKED', 'ACTIVE', 'COMPLETED', 'FAILED')),
    progress JSONB NOT NULL DEFAULT '{}'::JSONB,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, quest_id, node_id),
    FOREIGN KEY (player_uid, quest_id)
        REFERENCES quest_progress(player_uid, quest_id) ON DELETE CASCADE
);

CREATE TABLE flow_progress (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    flow_inc_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('ACTIVE', 'COMPLETED', 'ERROR')),
    last_action_id INTEGER NOT NULL DEFAULT 0,
    is_skipped BOOLEAN NOT NULL DEFAULT FALSE,
    client_error BOOLEAN NOT NULL DEFAULT FALSE,
    legacy_zon TEXT NOT NULL,
    source_updated_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, flow_inc_id)
);

CREATE TABLE guide_progress (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    guide_group_id INTEGER NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('TRIGGERED', 'COMPLETED')),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, guide_group_id)
);

CREATE TABLE cutscene_flags (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    cutscene_id BIGINT NOT NULL,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    skipped BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, cutscene_id)
);

CREATE TABLE world_state (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    state_key VARCHAR(128) NOT NULL,
    state_value JSONB NOT NULL DEFAULT '{}'::JSONB,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, state_key)
);

CREATE TABLE trigger_state (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    trigger_type VARCHAR(32) NOT NULL,
    trigger_id BIGINT NOT NULL,
    state JSONB NOT NULL DEFAULT '{}'::JSONB,
    fired_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, trigger_type, trigger_id)
);

CREATE TABLE map_marks (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    mark_id INTEGER NOT NULL,
    map_id INTEGER NOT NULL,
    mark_type INTEGER NOT NULL,
    config_id INTEGER NOT NULL DEFAULT 0,
    position_x REAL NOT NULL,
    position_y REAL NOT NULL,
    position_z REAL NOT NULL,
    is_trace INTEGER NOT NULL DEFAULT 0,
    locked BOOLEAN NOT NULL DEFAULT FALSE,
    state INTEGER NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, mark_id)
);

CREATE TABLE map_tracking (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    mark_id INTEGER NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, mark_id)
);

CREATE TABLE teleporter_progress (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    teleporter_id INTEGER NOT NULL,
    unlocked BOOLEAN NOT NULL DEFAULT TRUE,
    unlocked_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, teleporter_id)
);

CREATE INDEX quest_progress_status_idx ON quest_progress(player_uid, status);
CREATE INDEX flow_progress_status_idx ON flow_progress(player_uid, status);
CREATE INDEX guide_progress_status_idx ON guide_progress(player_uid, status);
CREATE INDEX map_marks_map_idx ON map_marks(player_uid, map_id);

INSERT INTO player_progress_state (player_uid)
SELECT uid FROM players
ON CONFLICT (player_uid) DO NOTHING;

COMMENT ON TABLE player_progress_state IS 'Lossless Zig guide/map snapshots and repeatable-import revision';
COMMENT ON TABLE quest_progress IS 'Player quest headers; static quest definitions remain in BinData';
COMMENT ON TABLE quest_node_progress IS 'Per-node quest execution state';
COMMENT ON TABLE flow_progress IS 'Runtime Flow instances reported by the 3.7 client';
COMMENT ON TABLE guide_progress IS 'Triggered and completed client guide groups';
COMMENT ON TABLE world_state IS 'Extensible low-frequency player world flags';
COMMENT ON TABLE trigger_state IS 'Idempotent fired trigger ledger';
COMMENT ON TABLE map_marks IS 'Relational projection of custom marks in map_info';
COMMENT ON TABLE teleporter_progress IS 'Teleporters actually used by the player';
