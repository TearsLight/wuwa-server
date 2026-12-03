CREATE TABLE players (
    uid BIGINT PRIMARY KEY REFERENCES accounts(uid) ON DELETE CASCADE,
    display_name VARCHAR(64) NOT NULL DEFAULT '',
    level INTEGER NOT NULL DEFAULT 1 CHECK (level > 0),
    legacy_basic_info TEXT,
    basic_info_source_updated_at TIMESTAMPTZ,
    state_revision BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE player_last_scene (
    player_uid BIGINT PRIMARY KEY REFERENCES players(uid) ON DELETE CASCADE,
    instance_id INTEGER NOT NULL DEFAULT 8,
    position_x DOUBLE PRECISION,
    position_y DOUBLE PRECISION,
    position_z DOUBLE PRECISION,
    rotation_x DOUBLE PRECISION,
    rotation_y DOUBLE PRECISION,
    rotation_z DOUBLE PRECISION,
    legacy_last_scene TEXT,
    legacy_scene_instance TEXT,
    last_scene_source_updated_at TIMESTAMPTZ,
    scene_instance_source_updated_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE player_sessions (
    token VARCHAR(64) PRIMARY KEY,
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    client_user_id_hash CHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'ACTIVE', 'EXPIRED', 'CLOSED')),
    issued_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    closed_at TIMESTAMPTZ
);

CREATE INDEX player_sessions_player_uid_idx ON player_sessions(player_uid);
CREATE INDEX player_sessions_status_expires_idx ON player_sessions(status, expires_at);

INSERT INTO players (uid, display_name, level)
SELECT uid, LEFT(SPLIT_PART(email, '@', 1), 64), 1
FROM accounts
ON CONFLICT (uid) DO NOTHING;

INSERT INTO player_last_scene (player_uid, instance_id)
SELECT uid, 8
FROM players
ON CONFLICT (player_uid) DO NOTHING;

COMMENT ON TABLE players IS 'Database-owned player identity and imported gameplay snapshot';
COMMENT ON TABLE player_last_scene IS 'Last known scene, position and lossless Zig ZON snapshots';
COMMENT ON TABLE player_sessions IS 'Single-use game login tickets issued by the Java login service';
