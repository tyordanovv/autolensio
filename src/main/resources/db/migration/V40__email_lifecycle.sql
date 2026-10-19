-- Email lifecycle: separate consent for product notifications, user activity, and a send log
-- that makes automated emails idempotent and measurable.

-- Product notifications about the user's own account (onboarding nudges, garage updates) get
-- their own opt-out switch, separate from marketing_consent (campaigns). Default true: they are
-- part of the service a dealer signed up for, and turning them off must not also stop campaigns
-- (or the other way round).
ALTER TABLE users ADD COLUMN service_notifications BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE users ADD COLUMN service_notifications_updated_at TIMESTAMPTZ;

-- Last authenticated request, throttled to one write an hour. last_login_at only moves on an
-- explicit login, and sessions outlive a day, so it under-reports every active dealer.
ALTER TABLE users ADD COLUMN last_seen_at TIMESTAMPTZ;

-- When the email was verified. NULL for accounts verified before this migration: onboarding
-- nudges key on it, and leaving old accounts NULL keeps them out of a first-deploy blast.
ALTER TABLE users ADD COLUMN email_verified_at TIMESTAMPTZ;

COMMENT ON COLUMN users.service_notifications IS 'Opt-out for product notifications (onboarding, garage). Independent of marketing_consent.';
COMMENT ON COLUMN users.last_seen_at IS 'Last authenticated request, written at most hourly. Use this, not last_login_at, for activity.';
COMMENT ON COLUMN users.email_verified_at IS 'When the email was verified; NULL for unverified accounts and those verified before V40.';

CREATE TABLE lifecycle_emails (
    id             VARCHAR(36)  NOT NULL,
    user_id        VARCHAR(255) NOT NULL,
    email_type     VARCHAR(40)  NOT NULL,
    dedupe_key     VARCHAR(64)  NOT NULL,
    category       VARCHAR(20)  NOT NULL,
    tracking_token VARCHAR(64)  NOT NULL,
    sent_at        TIMESTAMPTZ  NOT NULL,
    opened_at      TIMESTAMPTZ,
    clicked_at     TIMESTAMPTZ,
    CONSTRAINT lifecycle_emails_pkey PRIMARY KEY (id),
    CONSTRAINT fk_lifecycle_email_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_lifecycle_email_once UNIQUE (user_id, email_type, dedupe_key),
    CONSTRAINT uk_lifecycle_email_token UNIQUE (tracking_token)
);

CREATE INDEX idx_lifecycle_emails_user_sent ON lifecycle_emails(user_id, sent_at DESC);

COMMENT ON TABLE lifecycle_emails IS 'One row per automated email sent to a user. (user_id, email_type, dedupe_key) is unique, which is what makes each lifecycle email send at most once.';
COMMENT ON COLUMN lifecycle_emails.dedupe_key IS 'What "once" means for this type: "1"/"2" for numbered reminders, a date for at-most-daily emails.';
COMMENT ON COLUMN lifecycle_emails.tracking_token IS 'Carried by the open pixel and the et= click parameter on app links.';

-- Admin campaigns already record opens; clicks come from the same et= parameter.
ALTER TABLE admin_email_recipients ADD COLUMN clicked_at TIMESTAMPTZ;
