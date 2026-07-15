-- Consumers can now optionally enter their car's power; capture it on the lead so the
-- report basis (which PS band was requested) is recoverable alongside the other spec fields.
ALTER TABLE consumer_leads ADD COLUMN ps INT;
