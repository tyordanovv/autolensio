CREATE TABLE dealer_cars (
    id           BIGSERIAL    NOT NULL,
    user_id      VARCHAR(255) NOT NULL,
    make         VARCHAR(255) NOT NULL,
    model        VARCHAR(255) NOT NULL,
    generation   VARCHAR(255),
    year         INTEGER      NOT NULL,
    km           INTEGER      NOT NULL,
    ps           INTEGER      NOT NULL,
    fuel_type    VARCHAR(50),
    gearbox      VARCHAR(50),
    engine_size  VARCHAR(50),
    color        VARCHAR(100),
    awd          BOOLEAN      NOT NULL DEFAULT FALSE,
    price        INTEGER      NOT NULL,
    status       VARCHAR(20)  NOT NULL DEFAULT 'WAITING',
    published_at TIMESTAMPTZ,
    sold_at      TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT dealer_cars_pkey PRIMARY KEY (id),
    CONSTRAINT dealer_cars_status_check CHECK (status IN ('WAITING', 'PUBLISHED', 'PREPAID', 'SOLD'))
);

CREATE INDEX idx_dealer_cars_user_id    ON dealer_cars(user_id);
CREATE INDEX idx_dealer_cars_status     ON dealer_cars(status);
CREATE INDEX idx_dealer_cars_created_at ON dealer_cars(created_at DESC);

COMMENT ON TABLE  dealer_cars             IS 'Cars submitted by dealers for tracking and eventual import into analytics';
COMMENT ON COLUMN dealer_cars.status      IS 'Lifecycle status: WAITING, PUBLISHED, PREPAID, SOLD';
COMMENT ON COLUMN dealer_cars.user_id     IS 'References users.id — the dealer who submitted the car';
COMMENT ON COLUMN dealer_cars.published_at IS 'Date when the car was listed/put on sale';
COMMENT ON COLUMN dealer_cars.sold_at     IS 'Date when the car was sold';
