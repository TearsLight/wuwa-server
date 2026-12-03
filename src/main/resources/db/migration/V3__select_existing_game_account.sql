INSERT INTO game_account_selection (slot, account_uid, updated_at)
SELECT 1, uid, CURRENT_TIMESTAMP
FROM accounts
ORDER BY last_login_at DESC NULLS LAST, created_at DESC
LIMIT 1
ON CONFLICT (slot) DO NOTHING;
