-- End-client leads from the public landing-page valuation form (market-insights-hub).
-- One row per (email, intent): repeat submissions update the spec and bump the counters,
-- so the table stays a deduplicated contact list for future communication.
CREATE TABLE consumer_leads (
    email             VARCHAR(255) NOT NULL,
    intent            VARCHAR(10)  NOT NULL,  -- SELL / BUY
    phone             VARCHAR(50),
    make              VARCHAR(100) NOT NULL,
    model             VARCHAR(100) NOT NULL,
    generation        VARCHAR(100) NOT NULL,
    fuel              VARCHAR(50),
    all_wheel_drive   BOOLEAN,
    year              INT          NOT NULL,
    km                INT,
    request_count     INT          NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    last_requested_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT consumer_leads_pkey PRIMARY KEY (email, intent)
);

CREATE INDEX idx_consumer_leads_created_at ON consumer_leads(created_at DESC);
