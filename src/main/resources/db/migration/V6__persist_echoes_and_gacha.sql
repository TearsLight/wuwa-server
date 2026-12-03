ALTER TABLE player_asset_state
    ADD COLUMN legacy_echo_presets TEXT,
    ADD COLUMN echo_presets_source_updated_at TIMESTAMPTZ,
    ADD COLUMN legacy_gacha TEXT,
    ADD COLUMN gacha_source_updated_at TIMESTAMPTZ;

ALTER TABLE player_roles
    ADD COLUMN duplicate_count INTEGER NOT NULL DEFAULT 0 CHECK (duplicate_count >= 0);

CREATE TABLE player_echoes (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    echo_uid INTEGER NOT NULL,
    item_id INTEGER NOT NULL,
    function_value INTEGER NOT NULL DEFAULT 0,
    level INTEGER NOT NULL DEFAULT 0 CHECK (level >= 0),
    experience BIGINT NOT NULL DEFAULT 0 CHECK (experience >= 0),
    fetter_group_id INTEGER NOT NULL DEFAULT 0,
    skin_id INTEGER NOT NULL DEFAULT 0,
    equipped_role_id INTEGER,
    equipped_slot SMALLINT NOT NULL DEFAULT -1 CHECK (equipped_slot BETWEEN -1 AND 4),
    legacy_zon TEXT NOT NULL,
    source_updated_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, echo_uid),
    FOREIGN KEY (player_uid, equipped_role_id)
        REFERENCES player_roles(player_uid, role_id) DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE player_echo_properties (
    player_uid BIGINT NOT NULL,
    echo_uid INTEGER NOT NULL,
    property_kind VARCHAR(16) NOT NULL CHECK (property_kind IN ('MAIN', 'SUB', 'UNACK')),
    slot_index SMALLINT NOT NULL CHECK (slot_index >= 0),
    property_id INTEGER NOT NULL,
    property_value INTEGER NOT NULL,
    PRIMARY KEY (player_uid, echo_uid, property_kind, slot_index),
    FOREIGN KEY (player_uid, echo_uid)
        REFERENCES player_echoes(player_uid, echo_uid) ON DELETE CASCADE
);

CREATE TABLE echo_presets (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    preset_uid INTEGER NOT NULL,
    name VARCHAR(64) NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, preset_uid)
);

CREATE TABLE echo_preset_slots (
    player_uid BIGINT NOT NULL,
    preset_uid INTEGER NOT NULL,
    slot_index SMALLINT NOT NULL CHECK (slot_index BETWEEN 0 AND 4),
    echo_uid INTEGER NOT NULL,
    PRIMARY KEY (player_uid, preset_uid, slot_index),
    FOREIGN KEY (player_uid, preset_uid)
        REFERENCES echo_presets(player_uid, preset_uid) ON DELETE CASCADE,
    FOREIGN KEY (player_uid, echo_uid)
        REFERENCES player_echoes(player_uid, echo_uid) ON DELETE CASCADE
);

CREATE TABLE gacha_banners (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    gacha_id INTEGER NOT NULL,
    selected_pool_id INTEGER NOT NULL DEFAULT 0,
    daily_pulls INTEGER NOT NULL DEFAULT 0 CHECK (daily_pulls >= 0),
    total_pulls BIGINT NOT NULL DEFAULT 0 CHECK (total_pulls >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, gacha_id)
);

CREATE TABLE gacha_states (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    bucket_id INTEGER NOT NULL,
    pity_five INTEGER NOT NULL DEFAULT 0 CHECK (pity_five >= 0),
    pity_four INTEGER NOT NULL DEFAULT 0 CHECK (pity_four >= 0),
    guarantee_five BOOLEAN NOT NULL DEFAULT FALSE,
    guarantee_four BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, bucket_id)
);

CREATE TABLE gacha_requests (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    request_id UUID NOT NULL,
    gacha_id INTEGER NOT NULL,
    pool_id INTEGER NOT NULL,
    pull_count SMALLINT NOT NULL CHECK (pull_count IN (1, 10)),
    cost_item_id INTEGER NOT NULL,
    cost_amount INTEGER NOT NULL CHECK (cost_amount > 0),
    response_json JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, request_id)
);

CREATE TABLE gacha_history (
    history_id BIGSERIAL PRIMARY KEY,
    player_uid BIGINT NOT NULL,
    request_id UUID NOT NULL,
    pull_index SMALLINT NOT NULL CHECK (pull_index BETWEEN 0 AND 9),
    gacha_id INTEGER NOT NULL,
    pool_id INTEGER NOT NULL,
    reward_kind VARCHAR(16) NOT NULL CHECK (reward_kind IN ('ROLE', 'WEAPON')),
    reward_id INTEGER NOT NULL,
    reward_uid INTEGER,
    rarity SMALLINT NOT NULL CHECK (rarity BETWEEN 3 AND 5),
    featured BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (player_uid, request_id, pull_index),
    FOREIGN KEY (player_uid, request_id)
        REFERENCES gacha_requests(player_uid, request_id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED
);

CREATE INDEX player_echoes_item_id_idx ON player_echoes(item_id);
CREATE INDEX player_echoes_equipped_idx ON player_echoes(player_uid, equipped_role_id, equipped_slot);
CREATE INDEX gacha_history_player_time_idx ON gacha_history(player_uid, created_at DESC);

COMMENT ON TABLE player_echoes IS 'Relational projection of state/player/{uid}/echo/{echo_uid}';
COMMENT ON TABLE player_echo_properties IS 'Main, sub and unacknowledged Echo property rolls';
COMMENT ON TABLE echo_presets IS 'Echo equipment preset headers';
COMMENT ON TABLE gacha_states IS 'Shared pity and featured guarantees keyed by Zig rule group';
COMMENT ON TABLE gacha_requests IS 'Idempotency ledger and immutable response for each convene request';
COMMENT ON TABLE gacha_history IS 'Per-pull convene audit history';
