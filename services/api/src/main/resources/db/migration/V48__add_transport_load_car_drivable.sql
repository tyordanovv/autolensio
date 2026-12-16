-- Whether a load's cars run. A car that does not has to be winched onto the transporter, so a
-- carrier needs to know before calling: every save now says it for each line (TransportLoad).
-- Null only on lines saved before this column, when dealers were not asked; carriers then see
-- nothing either way.
ALTER TABLE transport_load_cars
    ADD COLUMN drivable BOOLEAN;

COMMENT ON COLUMN transport_load_cars.drivable IS 'True when the line''s cars can be driven onto the transporter, false when they have to be winched. Required on every save; null only on lines saved before V48.';
