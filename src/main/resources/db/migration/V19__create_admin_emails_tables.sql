CREATE TABLE admin_emails (
    id         VARCHAR(255) NOT NULL,
    subject    VARCHAR(255) NOT NULL,
    body_html  TEXT         NOT NULL,
    sent_by    VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT admin_emails_pkey       PRIMARY KEY (id),
    CONSTRAINT fk_admin_emails_sent_by FOREIGN KEY (sent_by) REFERENCES users(id)
);

CREATE INDEX idx_admin_emails_created_at ON admin_emails(created_at DESC);

CREATE TABLE admin_email_recipients (
    id              VARCHAR(255) NOT NULL,
    admin_email_id  VARCHAR(255) NOT NULL,
    user_id         VARCHAR(255) NOT NULL,
    recipient_email VARCHAR(255) NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    error_message   VARCHAR(500),
    tracking_token  VARCHAR(64)  NOT NULL,
    sent_at         TIMESTAMPTZ,
    opened_at       TIMESTAMPTZ,
    CONSTRAINT admin_email_recipients_pkey     PRIMARY KEY (id),
    CONSTRAINT uk_admin_email_recipients_token UNIQUE (tracking_token),
    CONSTRAINT fk_aer_admin_email FOREIGN KEY (admin_email_id) REFERENCES admin_emails(id) ON DELETE CASCADE,
    CONSTRAINT fk_aer_user        FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE INDEX idx_aer_admin_email_id ON admin_email_recipients(admin_email_id);
