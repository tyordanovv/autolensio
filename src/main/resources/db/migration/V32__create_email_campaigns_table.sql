CREATE TABLE email_campaigns (
    id                   VARCHAR(255) NOT NULL,
    period               VARCHAR(7)   NOT NULL,
    subject              VARCHAR(255) NOT NULL,
    body_html            TEXT         NOT NULL,
    status               VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    generated_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    sent_at              TIMESTAMPTZ,
    sent_admin_email_id  VARCHAR(255),
    CONSTRAINT email_campaigns_pkey PRIMARY KEY (id),
    CONSTRAINT uk_email_campaigns_period UNIQUE (period),
    CONSTRAINT fk_email_campaigns_sent_admin_email FOREIGN KEY (sent_admin_email_id) REFERENCES admin_emails(id)
);
