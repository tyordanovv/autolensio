-- Transport trips posted by carrier accounts, and the ordered stops that make up a route.
-- A dealer's "from X to Y" search matches a trip when X appears at an earlier stop than Y —
-- this is how groupage carriers work: they pick up along a route, not point-to-point only.
-- Matching itself is done in Java (TransportTrip.matchesRoute), the same "fetch raw, compute
-- in Java" shape as the rest of the analytics — trip volume is tiny at this stage, so a plain
-- in-memory scan over upcoming trips is simpler than a self-join and easier to unit test.
CREATE TABLE transport_trips (
    id             BIGSERIAL     NOT NULL,
    carrier_id     VARCHAR(255)  NOT NULL,
    departure_date DATE          NOT NULL,
    free_spots     INTEGER       NOT NULL,
    price_per_car  NUMERIC(10,2),
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    CONSTRAINT transport_trips_pkey PRIMARY KEY (id),
    CONSTRAINT fk_transport_trip_carrier FOREIGN KEY (carrier_id) REFERENCES users(id),
    CONSTRAINT chk_transport_trip_free_spots CHECK (free_spots >= 0),
    CONSTRAINT chk_transport_trip_price CHECK (price_per_car IS NULL OR price_per_car >= 0)
);

CREATE INDEX idx_transport_trips_carrier ON transport_trips(carrier_id);
-- Covers the dealer-search candidate query: upcoming trips that still have room.
CREATE INDEX idx_transport_trips_departure ON transport_trips(departure_date, free_spots);

COMMENT ON TABLE transport_trips IS 'A groupage trip posted by a carrier (users.account_type = CARRIER). Its route lives in transport_trip_stops.';
COMMENT ON COLUMN transport_trips.free_spots IS 'Cars still fitting on this trip. The carrier adjusts it directly (+/- in the UI); it is the number a dealer search filters and sorts on, and it must reach zero or the departure date must pass before the trip drops out of search.';
COMMENT ON COLUMN transport_trips.price_per_car IS 'Optional asking price per car. NULL means the carrier did not state one ("по договаряне" / negotiable in the UI).';

CREATE TABLE transport_trip_stops (
    id           BIGSERIAL    NOT NULL,
    trip_id      BIGINT       NOT NULL,
    position     INTEGER      NOT NULL,
    country_code VARCHAR(2)   NOT NULL,
    city         VARCHAR(100) NOT NULL,
    CONSTRAINT transport_trip_stops_pkey PRIMARY KEY (id),
    CONSTRAINT fk_transport_trip_stop_trip FOREIGN KEY (trip_id) REFERENCES transport_trips(id) ON DELETE CASCADE,
    CONSTRAINT uq_transport_trip_stop_position UNIQUE (trip_id, position)
);

CREATE INDEX idx_transport_trip_stops_trip ON transport_trip_stops(trip_id, position);

COMMENT ON TABLE transport_trip_stops IS 'Ordered stops of a transport_trips route: position 0 is the origin, the highest position is the final destination, anything between is a transit stop. A route search matches a trip when its "from" country sits at an earlier position than its "to" country.';

CREATE TABLE transport_contact_reveals (
    id          BIGSERIAL    NOT NULL,
    trip_id     BIGINT       NOT NULL,
    dealer_id   VARCHAR(255) NOT NULL,
    revealed_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT transport_contact_reveals_pkey PRIMARY KEY (id),
    CONSTRAINT fk_contact_reveal_trip   FOREIGN KEY (trip_id)   REFERENCES transport_trips(id) ON DELETE CASCADE,
    CONSTRAINT fk_contact_reveal_dealer FOREIGN KEY (dealer_id) REFERENCES users(id)
);

CREATE INDEX idx_contact_reveals_trip ON transport_contact_reveals(trip_id);

COMMENT ON TABLE transport_contact_reveals IS 'One row per time a dealer revealed a carrier''s contact details on a trip — the demand signal for the transport feature, the same role user_analytics_usage plays for model queries.';
