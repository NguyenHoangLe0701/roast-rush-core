ALTER TABLE refresh_tokens
    ADD COLUMN user_agent VARCHAR(300) NULL;
ALTER TABLE refresh_tokens
    ADD COLUMN ip_address VARCHAR(64) NULL;

CREATE INDEX idx_users_role_spent ON users (role, total_spent);
CREATE INDEX idx_refresh_tokens_user_revoked ON refresh_tokens (user_id, revoked);

