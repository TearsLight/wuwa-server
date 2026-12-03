CREATE TABLE player_asset_state (
    player_uid BIGINT PRIMARY KEY REFERENCES players(uid) ON DELETE CASCADE,
    legacy_inventory TEXT,
    legacy_formation TEXT,
    inventory_source_updated_at TIMESTAMPTZ,
    formation_source_updated_at TIMESTAMPTZ,
    asset_revision BIGINT NOT NULL DEFAULT 0,
    last_imported_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE player_roles (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    role_id INTEGER NOT NULL,
    level INTEGER NOT NULL DEFAULT 1 CHECK (level > 0),
    experience BIGINT NOT NULL DEFAULT 0 CHECK (experience >= 0),
    breakthrough INTEGER NOT NULL DEFAULT 0 CHECK (breakthrough >= 0),
    equipped_weapon_uid INTEGER,
    favor INTEGER NOT NULL DEFAULT 0 CHECK (favor >= 0),
    role_skin_id INTEGER NOT NULL DEFAULT 0,
    legacy_zon TEXT NOT NULL,
    source_updated_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, role_id)
);

CREATE TABLE player_weapons (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    weapon_uid INTEGER NOT NULL,
    item_id INTEGER NOT NULL,
    function_value INTEGER NOT NULL DEFAULT 0,
    level INTEGER NOT NULL DEFAULT 1 CHECK (level > 0),
    experience BIGINT NOT NULL DEFAULT 0 CHECK (experience >= 0),
    breach INTEGER NOT NULL DEFAULT 0 CHECK (breach >= 0),
    resonance_level INTEGER NOT NULL DEFAULT 1 CHECK (resonance_level > 0),
    equipped_role_id INTEGER,
    legacy_zon TEXT NOT NULL,
    source_updated_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, weapon_uid),
    FOREIGN KEY (player_uid, equipped_role_id)
        REFERENCES player_roles(player_uid, role_id) DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE player_items (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    item_id INTEGER NOT NULL,
    quantity BIGINT NOT NULL CHECK (quantity >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, item_id)
);

CREATE TABLE player_currencies (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    currency_code VARCHAR(32) NOT NULL,
    item_id INTEGER,
    amount BIGINT NOT NULL CHECK (amount >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, currency_code)
);

CREATE TABLE formations (
    player_uid BIGINT NOT NULL REFERENCES players(uid) ON DELETE CASCADE,
    formation_index SMALLINT NOT NULL CHECK (formation_index BETWEEN 0 AND 19),
    name VARCHAR(64),
    current_role_id INTEGER NOT NULL DEFAULT 0,
    is_current BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, formation_index)
);

CREATE TABLE formation_slots (
    player_uid BIGINT NOT NULL,
    formation_index SMALLINT NOT NULL,
    slot_index SMALLINT NOT NULL CHECK (slot_index BETWEEN 0 AND 2),
    role_id INTEGER NOT NULL,
    entity_id BIGINT NOT NULL DEFAULT -1,
    on_stage_without_control BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (player_uid, formation_index, slot_index),
    FOREIGN KEY (player_uid, formation_index)
        REFERENCES formations(player_uid, formation_index) ON DELETE CASCADE,
    FOREIGN KEY (player_uid, role_id)
        REFERENCES player_roles(player_uid, role_id) DEFERRABLE INITIALLY DEFERRED
);

CREATE INDEX player_roles_role_id_idx ON player_roles(role_id);
CREATE INDEX player_weapons_item_id_idx ON player_weapons(item_id);
CREATE INDEX player_items_item_id_idx ON player_items(item_id);
CREATE INDEX formation_slots_role_id_idx ON formation_slots(player_uid, role_id);

INSERT INTO player_asset_state (player_uid)
SELECT uid FROM players
ON CONFLICT (player_uid) DO NOTHING;

COMMENT ON TABLE player_asset_state IS 'Lossless Zig asset snapshots and repeatable-import revision';
COMMENT ON TABLE player_roles IS 'Relational projection of state/player/{uid}/role files';
COMMENT ON TABLE player_weapons IS 'Relational projection of state/player/{uid}/weapon files';
COMMENT ON TABLE player_items IS 'Stackable inventory items';
COMMENT ON TABLE player_currencies IS 'Transactional currency balances projected from basic_info';
COMMENT ON TABLE formations IS 'Player formation headers';
COMMENT ON TABLE formation_slots IS 'Ordered roles in each formation';
