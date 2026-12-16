-- A trip's truck size and an on/off switch, for the carrier app's trip card ("от 8 на автовоза",
-- "Активен").
--
-- capacity: how many cars the transporter carries in all. Free spots can never exceed it. Trips
-- posted before this column existed get 8, the usual two-deck transporter, or their free spots
-- when a carrier had already set more than that.
--
-- active: a paused trip (false) stays the carrier's but collects no loads and is left out of the
-- dealer trip search, without the carrier having to zero its free spots or delete it.

ALTER TABLE transport_trips ADD COLUMN capacity INTEGER;
UPDATE transport_trips SET capacity = GREATEST(8, free_spots);
ALTER TABLE transport_trips ALTER COLUMN capacity SET NOT NULL;
ALTER TABLE transport_trips ADD CONSTRAINT chk_transport_trip_capacity CHECK (capacity BETWEEN 1 AND 20);
ALTER TABLE transport_trips ADD CONSTRAINT chk_transport_trip_free_spots_fit CHECK (free_spots <= capacity);

ALTER TABLE transport_trips ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;

COMMENT ON COLUMN transport_trips.capacity IS 'Cars the transporter carries in all (1..20). free_spots <= capacity.';
COMMENT ON COLUMN transport_trips.active IS 'False while the carrier has paused the trip: it matches no loads and is not in dealer search.';
