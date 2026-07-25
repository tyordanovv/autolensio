-- Persisted when a dealer's storefront import scan succeeds, in normalized form
-- (https://<host>.mobile.bg, lowercase, no trailing slash). The scraper reads it once per
-- nightly run to auto-map newly ingested offers with a matching car_offers.dealer_url into
-- dealer_imported_offers. Deliberately NOT unique - two accounts may claim the same
-- storefront and each simply gets its own mappings.
ALTER TABLE users ADD COLUMN storefront_url VARCHAR(255);

COMMENT ON COLUMN users.storefront_url IS 'Normalized mobile.bg storefront URL from the dealer''s last successful import scan. Read by the scraper nightly to auto-map new offers into dealer_imported_offers. Not unique on purpose.';
