-- Dealer identity parsed from the offer detail page's div.dealer block during scraper
-- ingestion, or (dealer_url only) stamped by a dealer storefront import matching existing
-- rows. Deliberately no photo/logo columns here - listing photos live on
-- dealer_imported_offers, and logos are per-dealer, not per-offer.
ALTER TABLE car_offers ADD COLUMN dealer_url VARCHAR(255);
ALTER TABLE car_offers ADD COLUMN dealer_name VARCHAR(255);
ALTER TABLE car_offers ADD COLUMN dealer_location VARCHAR(255);

-- Partial: the bulk of rows are private sellers or pre-feature rows with NULL.
CREATE INDEX idx_car_offers_dealer_url ON car_offers (dealer_url) WHERE dealer_url IS NOT NULL;

COMMENT ON COLUMN car_offers.dealer_url IS 'Normalized dealer storefront URL (https://<host>.mobile.bg, lowercase, no trailing slash). NULL = private seller or row scraped before this column existed. Written by the scraper at detail-page parse and stamped by dealer storefront imports.';
COMMENT ON COLUMN car_offers.dealer_name IS 'Dealer display name from the detail page (e.g. "Chaika Cars"). Written by the scraper only.';
COMMENT ON COLUMN car_offers.dealer_location IS 'Dealer location text from the detail page (e.g. "гр. Бургас, Център"). Written by the scraper only.';
