-- Several cars in one load. A dealer back from an auction with a BMW, an Audi and two Golfs for
-- the same way home posts one load, not four: the car moves out of transport_loads into ordered
-- lines, each a model with an optional year and how many of it. Saved like a trip's stops: every
-- save deletes the lines and inserts them again (TransportLoadCommandAdapter, a bulk delete first).
CREATE TABLE transport_load_cars (
    id          BIGSERIAL     NOT NULL,
    load_id     BIGINT        NOT NULL,
    position    INTEGER       NOT NULL,
    description VARCHAR(120)  NOT NULL,
    car_year    INTEGER,
    car_count   INTEGER       NOT NULL DEFAULT 1,
    CONSTRAINT transport_load_cars_pkey PRIMARY KEY (id),
    CONSTRAINT fk_transport_load_car_load FOREIGN KEY (load_id) REFERENCES transport_loads(id) ON DELETE CASCADE,
    CONSTRAINT uq_transport_load_car_position UNIQUE (load_id, position),
    CONSTRAINT chk_transport_load_car_count CHECK (car_count >= 1)
);

-- Every load so far had one car (or several of the same): it becomes the load's only line.
INSERT INTO transport_load_cars (load_id, position, description, car_year, car_count)
SELECT id, 0, car_description, car_year, car_count
FROM transport_loads;

-- Dropping car_count drops chk_transport_load_count with it.
ALTER TABLE transport_loads
    DROP COLUMN car_description,
    DROP COLUMN car_year,
    DROP COLUMN car_count;

COMMENT ON TABLE transport_loads IS 'Cars a dealer wants moved from one city to another within a pickup window (the cars are in transport_load_cars). Carriers see the open ones, those that fit their upcoming trips first.';
COMMENT ON TABLE transport_load_cars IS 'The cars of a load, in the order the dealer listed them: a model as the dealer wrote it, an optional year and how many of it. A load holds at most 20 cars in all (TransportLoad.MAX_CAR_COUNT).';
