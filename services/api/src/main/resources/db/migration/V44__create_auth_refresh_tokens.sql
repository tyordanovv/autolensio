-- Refresh tokens: how the apps stay signed in for weeks while the access token (JWT) lasts a day.
-- Every sign-in starts a session (session_id). Each refresh swaps the presented token for a new
-- one in the same session and stamps the old one's rotated_at; presenting a rotated token again
-- after a short grace period means it was copied, and the whole session is revoked. Sign-out
-- revokes one session, a password change all but the current one, a password reset all of them.
-- Only a SHA-256 hash of each token is stored, so a copy of this table opens no session.
CREATE TABLE auth_refresh_tokens (
    id                 BIGSERIAL    NOT NULL,
    user_id            VARCHAR(255) NOT NULL,
    token_hash         VARCHAR(64)  NOT NULL,
    session_id         VARCHAR(36)  NOT NULL,
    session_started_at TIMESTAMPTZ  NOT NULL,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    expires_at         TIMESTAMPTZ  NOT NULL,
    rotated_at         TIMESTAMPTZ,
    revoked_at         TIMESTAMPTZ,
    CONSTRAINT auth_refresh_tokens_pkey PRIMARY KEY (id),
    CONSTRAINT uq_auth_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_auth_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_auth_refresh_tokens_session ON auth_refresh_tokens(session_id);
CREATE INDEX idx_auth_refresh_tokens_user ON auth_refresh_tokens(user_id);
-- The nightly purge of expired tokens.
CREATE INDEX idx_auth_refresh_tokens_expires ON auth_refresh_tokens(expires_at);

COMMENT ON TABLE auth_refresh_tokens IS 'Refresh tokens behind signed-in sessions (AuthSessionService). One row per token; the tokens of one sign-in share session_id, which access tokens carry as the sid claim.';
COMMENT ON COLUMN auth_refresh_tokens.token_hash IS 'Hex SHA-256 of the token value. The value itself is never stored.';
COMMENT ON COLUMN auth_refresh_tokens.session_started_at IS 'When the sign-in that started the session happened. No token of the session expires later than this plus app.jwt.refresh.max-days.';
COMMENT ON COLUMN auth_refresh_tokens.rotated_at IS 'When this token was swapped for a successor. Using it again after app.jwt.refresh.reuse-grace-seconds revokes the session.';
COMMENT ON COLUMN auth_refresh_tokens.revoked_at IS 'Set by sign-out, a password change or reset, a detected reuse, or a refresh for an account that can no longer sign in.';
