-- Marketing/campaign email consent, ToS acceptance evidence, and a stable per-user token for
-- one-click unsubscribe links (long-lived, reused across every campaign send - not per-message,
-- unlike admin_email_recipients.tracking_token which is per-send).
ALTER TABLE users
    ADD COLUMN marketing_consent BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN marketing_consent_updated_at TIMESTAMP,
    ADD COLUMN terms_accepted_at TIMESTAMP,
    ADD COLUMN terms_version VARCHAR(40),
    ADD COLUMN unsubscribe_token VARCHAR(64);

-- Backfill so every existing user can appear in an unsubscribe link immediately; new users get
-- theirs at creation time in User.create(). terms_accepted_at/terms_version stay NULL for
-- existing rows - we have no evidence of when/whether they actually accepted, and backfilling a
-- fake timestamp would misrepresent that evidence.
UPDATE users SET unsubscribe_token = replace(gen_random_uuid()::text, '-', '') WHERE unsubscribe_token IS NULL;
ALTER TABLE users ALTER COLUMN unsubscribe_token SET NOT NULL;
CREATE UNIQUE INDEX uk_users_unsubscribe_token ON users (unsubscribe_token);

COMMENT ON COLUMN users.marketing_consent IS 'Opt-in to marketing/campaign emails. Defaults false for existing users - no assumed consent. Set via PATCH /api/users/me/email-preferences or the public token-based unsubscribe page.';
COMMENT ON COLUMN users.marketing_consent_updated_at IS 'When marketing_consent last changed, so consent (or withdrawal of it) has an evidenced date.';
COMMENT ON COLUMN users.terms_accepted_at IS 'When the user accepted terms_version. NULL for accounts created before this was tracked.';
COMMENT ON COLUMN users.terms_version IS 'Version string of the Terms of Service accepted at registration, matching login-anchor''s TERMS_VERSION (src/lib/legal.ts) at the time.';
COMMENT ON COLUMN users.unsubscribe_token IS 'Opaque token embedded in admin campaign emails to resolve the recipient on the public email-preferences page. Not single-use.';
