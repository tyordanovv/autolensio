-- Official registration data from the Ministry of Interior (МВР/КАТ), published monthly on
-- data.egov.bg under CC-BY, plus a few Eurostat fleet series for national context.
--
-- МВР publishes one dataset per month ("Регистрирани ППС към дата 01.MM.YYYY"); its flow tables are
-- year-to-date, so a month's registrations are this snapshot minus the previous one of the same year.
-- We store the derived monthly flows, never the raw year-to-date tables: re-ingesting a month
-- recomputes it from the two snapshots, so nothing here depends on ingest order.

CREATE TABLE gov_source_snapshots (
    id                 BIGSERIAL    NOT NULL,
    source             VARCHAR(32)  NOT NULL,
    dataset_uri        VARCHAR(64)  NOT NULL,
    dataset_name       TEXT         NOT NULL,
    dataset_updated_at TIMESTAMPTZ,
    period_from        DATE,
    period_to          DATE,
    status             VARCHAR(16)  NOT NULL,
    flow_rows          INTEGER      NOT NULL DEFAULT 0,
    notes              TEXT,
    ingested_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT gov_source_snapshots_pkey PRIMARY KEY (id),
    CONSTRAINT uq_gov_source_snapshot UNIQUE (source, dataset_uri),
    CONSTRAINT chk_gov_source_snapshot_status CHECK (status IN ('INGESTED', 'FAILED', 'SKIPPED'))
);

COMMENT ON TABLE gov_source_snapshots IS 'One row per government dataset we looked at: what period it covers and what happened when we ingested it. The audit trail behind every gov_registration_flows row.';
COMMENT ON COLUMN gov_source_snapshots.notes IS 'Validation warnings (sum vs published total, negative year-to-date diffs clamped to 0) or the reason a dataset was skipped.';

CREATE TABLE gov_registration_flows (
    month             DATE         NOT NULL,
    months_covered    SMALLINT     NOT NULL DEFAULT 1,
    measure           VARCHAR(16)  NOT NULL,
    make_raw          VARCHAR(120) NOT NULL DEFAULT '',
    model_raw         VARCHAR(200) NOT NULL DEFAULT '',
    vehicle_condition VARCHAR(8)   NOT NULL,
    dimension         VARCHAR(120) NOT NULL DEFAULT '',
    registrations     INTEGER      NOT NULL,
    snapshot_id       BIGINT       NOT NULL,
    CONSTRAINT gov_registration_flows_pkey PRIMARY KEY (month, measure, make_raw, model_raw, vehicle_condition, dimension),
    CONSTRAINT fk_gov_flow_snapshot FOREIGN KEY (snapshot_id) REFERENCES gov_source_snapshots(id) ON DELETE CASCADE,
    CONSTRAINT chk_gov_flow_measure CHECK (measure IN ('FIRST_REG', 'REGION', 'POWER', 'FUEL', 'AGE')),
    CONSTRAINT chk_gov_flow_condition CHECK (vehicle_condition IN ('NEW', 'USED', 'OTHER', 'ALL')),
    CONSTRAINT chk_gov_flow_registrations CHECK (registrations > 0)
);

-- Per-model reads join on the raw strings, then filter by measure and month.
CREATE INDEX idx_gov_flows_model ON gov_registration_flows(make_raw, model_raw, measure, month);
CREATE INDEX idx_gov_flows_measure_month ON gov_registration_flows(measure, month);

COMMENT ON TABLE gov_registration_flows IS 'Monthly first registrations of passenger cars (category M1) from МВР open data, one row per month × measure × raw make/model × new/used × dimension. Only non-zero cells are stored.';
COMMENT ON COLUMN gov_registration_flows.month IS 'First day of the last month the flow covers.';
COMMENT ON COLUMN gov_registration_flows.months_covered IS 'Normally 1. Larger only when a monthly snapshot is missing upstream, so the diff spans the gap.';
COMMENT ON COLUMN gov_registration_flows.measure IS 'FIRST_REG: by make/model. REGION: by make/model/oblast. POWER: by make/model/kW band. FUEL: by make/model/fuel (all vehicle types, aggregated over regions; only meaningful through a mapped car model). AGE: national, by age at first registration (make/model empty).';
COMMENT ON COLUMN gov_registration_flows.vehicle_condition IS 'NEW/USED/OTHER as МВР labels them ("нови", "употр.", "други"; what "други" contains is unconfirmed). ALL for AGE, which has no split.';
COMMENT ON COLUMN gov_registration_flows.make_raw IS 'As published: Cyrillic, free text from the registration certificate. Mapped to our catalog only through gov_model_aliases.';

CREATE TABLE gov_model_aliases (
    make_raw    VARCHAR(120) NOT NULL,
    model_raw   VARCHAR(200) NOT NULL,
    make        VARCHAR(100),
    model       VARCHAR(100),
    status      VARCHAR(16)  NOT NULL,
    method      VARCHAR(32)  NOT NULL,
    confidence  NUMERIC(3,2) NOT NULL DEFAULT 0,
    reviewed_by VARCHAR(255),
    reviewed_at TIMESTAMPTZ,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT gov_model_aliases_pkey PRIMARY KEY (make_raw, model_raw),
    CONSTRAINT chk_gov_alias_status CHECK (status IN ('SUGGESTED', 'CONFIRMED', 'REJECTED', 'UNMATCHED')),
    CONSTRAINT chk_gov_alias_target CHECK ((status IN ('SUGGESTED', 'CONFIRMED')) = (make IS NOT NULL AND model IS NOT NULL))
);

CREATE INDEX idx_gov_model_aliases_target ON gov_model_aliases(lower(make), lower(model));

COMMENT ON TABLE gov_model_aliases IS 'Maps a raw МВР make/model string (e.g. "БМВ 320 Д Х ДРАЙВ") to one catalog make/model ("bmw", "3 Series"). Auto-suggested after each ingest, reviewed by an admin. A raw string counts toward a car model when CONFIRMED, or SUGGESTED at or above app.govdata.alias-auto-min-confidence.';
COMMENT ON COLUMN gov_model_aliases.method IS 'How the target was found: TRANSLITERATION, FIX_TABLE, BMW_SERIES, MANUAL. Kept so a bad rule can be found and its suggestions reset.';

CREATE TABLE eurostat_observations (
    dataset      VARCHAR(40)  NOT NULL,
    geo          VARCHAR(16)  NOT NULL,
    series_key   VARCHAR(200) NOT NULL,
    series_label VARCHAR(300) NOT NULL,
    period       VARCHAR(10)  NOT NULL,
    value        NUMERIC      NOT NULL,
    fetched_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT eurostat_observations_pkey PRIMARY KEY (dataset, geo, series_key, period)
);

COMMENT ON TABLE eurostat_observations IS 'Eurostat series (passenger-car fleet by age and fuel) for Bulgaria and the EU, refreshed weekly. series_key is the non-time dimensions as "dim=code;dim=code".';
