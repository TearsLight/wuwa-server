CREATE TABLE game_account_selection (
    slot SMALLINT PRIMARY KEY CHECK (slot = 1),
    account_uid BIGINT NOT NULL REFERENCES accounts(uid) ON DELETE CASCADE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE game_login_sessions (
    token VARCHAR(64) PRIMARY KEY,
    account_uid BIGINT NOT NULL REFERENCES accounts(uid) ON DELETE CASCADE,
    client_user_id_hash CHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX game_login_sessions_account_uid_idx ON game_login_sessions(account_uid);
CREATE INDEX game_login_sessions_expires_at_idx ON game_login_sessions(expires_at);

COMMENT ON TABLE game_account_selection IS 'Singleton selection of the web account used by the local game client';
COMMENT ON TABLE game_login_sessions IS 'Short-lived bridge from HTTP login tokens to persistent account UIDs';
