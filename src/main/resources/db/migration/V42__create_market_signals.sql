-- "Пазарни сигнали": per car model, how deep the mobile.bg supply is relative to national used imports
-- (МВР first registrations), plus a STOCK / AVOID / NICHE / WATCH signal derived from that and the model's
-- own liquidity. One run per computation, kept forever: the history is the public track record of what
-- was signalled when, so a run is never updated after it is written.

CREATE TABLE market_signal_runs (
    id                   BIGSERIAL    NOT NULL,
    as_of                DATE         NOT NULL,
    imports_from         DATE         NOT NULL,
    imports_to           DATE         NOT NULL,
    market_p30_pct       NUMERIC(5,1),
    median_mds_days      INTEGER,
    national_used_12m    INTEGER      NOT NULL,
    national_trend_pct   NUMERIC(6,1),
    models_evaluated     INTEGER      NOT NULL,
    trigger              VARCHAR(16)  NOT NULL,
    trends               JSONB,
    computed_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT market_signal_runs_pkey PRIMARY KEY (id),
    CONSTRAINT uq_market_signal_runs_as_of UNIQUE (as_of)
);

COMMENT ON TABLE market_signal_runs IS 'One computation of market signals. as_of is the listing-side date (liquidity is measured as of it); imports_from/imports_to are the 12 complete МВР months it was compared against, never later than the month before as_of.';
COMMENT ON COLUMN market_signal_runs.market_p30_pct IS 'Median Kaplan–Meier P(sold within 30 days) across the models with enough listings: the "market" a STOCK model has to beat.';
COMMENT ON COLUMN market_signal_runs.trends IS 'National context shown on the screen as of this run: seasonal calendar of used imports and the fuel/age mix tiles. JSON, shape owned by MarketTrendsView.';

CREATE TABLE market_signals (
    run_id                 BIGINT       NOT NULL,
    make                   VARCHAR(100) NOT NULL,
    model                  VARCHAR(100) NOT NULL,
    used_imports_12m       INTEGER      NOT NULL,
    used_imports_prev_12m  INTEGER      NOT NULL,
    import_trend_pct       NUMERIC(6,1),
    import_trend           VARCHAR(8),
    active_count           INTEGER      NOT NULL,
    sold_90d               INTEGER      NOT NULL,
    str90_pct              NUMERIC(5,1),
    p30_pct                NUMERIC(5,1),
    p30_se_pct             NUMERIC(5,2),
    mds_days               INTEGER,
    stale90_pct            NUMERIC(5,1),
    supply_cover_months    NUMERIC(5,1),
    depth_tier             VARCHAR(12),
    signal                 VARCHAR(8),
    confidence             VARCHAR(8),
    signal_28d_ago         VARCHAR(8),
    exclusion              VARCHAR(16),
    scope_floor_year       SMALLINT,
    coverage_start         DATE,
    CONSTRAINT market_signals_pkey PRIMARY KEY (run_id, make, model),
    CONSTRAINT fk_market_signals_run FOREIGN KEY (run_id) REFERENCES market_signal_runs(id) ON DELETE CASCADE,
    CONSTRAINT chk_market_signals_signal CHECK (signal IN ('STOCK', 'AVOID', 'NICHE', 'WATCH')),
    CONSTRAINT chk_market_signals_confidence CHECK (confidence IN ('HIGH', 'MEDIUM')),
    CONSTRAINT chk_market_signals_tier CHECK (depth_tier IN ('THIN', 'NORMAL', 'SATURATED')),
    CONSTRAINT chk_market_signals_trend CHECK (import_trend IN ('UP', 'DOWN', 'STABLE')),
    CONSTRAINT chk_market_signals_signal_confidence CHECK ((signal IS NULL) = (confidence IS NULL))
);

CREATE INDEX idx_market_signals_model ON market_signals(lower(make), lower(model));

COMMENT ON TABLE market_signals IS 'One row per catalog model per run. Every model that has listings gets a row, signalled or not, so the dashboard can show supply cover (or why it is hidden) for all of them.';
COMMENT ON COLUMN market_signals.supply_cover_months IS 'Live mobile.bg listings ÷ monthly national used imports (12-month average). NULL whenever exclusion is set or imports are below the gate.';
COMMENT ON COLUMN market_signals.p30_pct IS 'Kaplan–Meier P(sold within 30 days) over every listing since the model''s coverage start, live listings censored, left-truncated at coverage start.';
COMMENT ON COLUMN market_signals.signal_28d_ago IS 'The signal the same rules give when liquidity is reconstructed as of 28 days earlier. HIGH confidence needs it to agree.';
COMMENT ON COLUMN market_signals.exclusion IS 'Why no supply cover or signal: SCOPE_FLOOR (scraped only from a model year), NEW_MODEL (coverage too short), THIN_LISTINGS, LOW_IMPORTS, UNMAPPED (no МВР alias counts).';
COMMENT ON COLUMN market_signals.scope_floor_year IS 'The ot-YYYY floor of the model''s scrape endpoint, when it has one. Floors at or below analytics.market-signals.max-scope-floor-year still count as full scope.';

-- The monthly "Пазарни сигнали" email is a campaign draft like the market-movers one; one draft per kind per month.
ALTER TABLE email_campaigns ADD COLUMN kind VARCHAR(32) NOT NULL DEFAULT 'MARKET_MOVERS';
ALTER TABLE email_campaigns DROP CONSTRAINT uk_email_campaigns_period;
ALTER TABLE email_campaigns ADD CONSTRAINT uk_email_campaigns_kind_period UNIQUE (kind, period);
ALTER TABLE email_campaigns ADD CONSTRAINT chk_email_campaigns_kind CHECK (kind IN ('MARKET_MOVERS', 'MARKET_SIGNALS'));
