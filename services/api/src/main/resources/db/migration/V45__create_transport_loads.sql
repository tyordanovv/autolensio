-- Loads ("Товари"): cars a dealer wants moved, the other side of the transport board. A dealer
-- posts where the car is, where it goes, a pickup window and the car; carriers see the loads that
-- fit one of their upcoming trips (TransportLoad.fitsTrip: the pickup country before the delivery
-- country on the route, departure inside the pickup window) and reveal the dealer's contact. As
-- with trips, matching runs in Java over open loads: the volume is tiny and the rule stays one
-- unit-testable method. The deal itself happens off-platform, by phone.
CREATE TABLE transport_loads (
    id              BIGSERIAL     NOT NULL,
    dealer_id       VARCHAR(255)  NOT NULL,
    from_country    VARCHAR(2)    NOT NULL,
    from_city       VARCHAR(100)  NOT NULL,
    to_country      VARCHAR(2)    NOT NULL,
    to_city         VARCHAR(100)  NOT NULL,
    pickup_from     DATE          NOT NULL,
    pickup_to       DATE          NOT NULL,
    car_description VARCHAR(120)  NOT NULL,
    car_year        INTEGER,
    car_count       INTEGER       NOT NULL DEFAULT 1,
    price_per_car   NUMERIC(10,2),
    closed_at       TIMESTAMPTZ,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    CONSTRAINT transport_loads_pkey PRIMARY KEY (id),
    CONSTRAINT fk_transport_load_dealer FOREIGN KEY (dealer_id) REFERENCES users(id),
    CONSTRAINT chk_transport_load_window CHECK (pickup_to >= pickup_from),
    CONSTRAINT chk_transport_load_count CHECK (car_count >= 1),
    CONSTRAINT chk_transport_load_price CHECK (price_per_car IS NULL OR price_per_car >= 0)
);

CREATE INDEX idx_transport_loads_dealer ON transport_loads(dealer_id);
-- Covers the carrier-side candidate query: open loads whose pickup window has not passed.
CREATE INDEX idx_transport_loads_open ON transport_loads(pickup_to) WHERE closed_at IS NULL;

COMMENT ON TABLE transport_loads IS 'A car (or several of the same) a dealer wants moved from one city to another within a pickup window. Carriers see the open ones that fit their upcoming trips.';
COMMENT ON COLUMN transport_loads.price_per_car IS 'What the dealer offers per car. NULL means no price stated: carriers make an offer by phone.';
COMMENT ON COLUMN transport_loads.closed_at IS 'Set when the dealer found transport ("Намерих превоз"). A closed load is hidden from carriers but kept, with its contact reveals, as the demand signal.';

CREATE TABLE transport_load_contact_reveals (
    id          BIGSERIAL    NOT NULL,
    load_id     BIGINT       NOT NULL,
    carrier_id  VARCHAR(255) NOT NULL,
    revealed_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT transport_load_contact_reveals_pkey PRIMARY KEY (id),
    CONSTRAINT fk_load_reveal_load    FOREIGN KEY (load_id)    REFERENCES transport_loads(id) ON DELETE CASCADE,
    CONSTRAINT fk_load_reveal_carrier FOREIGN KEY (carrier_id) REFERENCES users(id)
);

CREATE INDEX idx_load_reveals_load ON transport_load_contact_reveals(load_id);

COMMENT ON TABLE transport_load_contact_reveals IS 'One row per time a carrier revealed a dealer''s contact on a load: the mirror of transport_contact_reveals, and the measure of whether loads bring carriers and dealers together.';
