-- Keep in car_offers only what the product reads.
--
-- car_extras, each listing's equipment lists, was about 80% of the table's data and fed nothing
-- but the all_wheel_drive backfill. Three of its flags are kept as columns:
--   all_wheel_drive  "4x4"
--   new_import       "Нов внос": imported and not yet registered here, which moves the price
--   damaged          "Катастрофирал" or "На части": left out of every price and days-to-sell
--                    statistic (CarOfferAnalyticsRepository, MarketListingPersistenceAdapter)
-- vin is personal data (CJEU C-319/22) that no code reads; color, euro_standard, engine_size,
-- category, produced and power_range are read by nothing either.
--
-- Expand, then contract. The columns are emptied here, not dropped, because the scraper's INSERT
-- names them until it is redeployed. Until then the nightly listing-flags sweep
-- (CarOfferAnalyticsRepository.extractListingFlagsBatch) takes the flags from every row the old
-- scraper still writes and empties the same columns again. A later migration drops them.
--
-- Nothing here touches updated_at. The space comes back only when the table is rewritten, by hand
-- at a quiet hour, outside the 03:00 jobs and the scraper's run: VACUUM FULL car_offers;

ALTER TABLE car_offers ADD COLUMN new_import BOOLEAN;
ALTER TABLE car_offers ADD COLUMN damaged BOOLEAN;

COMMENT ON COLUMN car_offers.new_import IS 'Нов внос on the listing: imported, not yet registered in Bulgaria. False when the listing does not say so, also when its detail page could not be read.';
COMMENT ON COLUMN car_offers.damaged IS 'Катастрофирал or На части on the listing. Damaged cars are left out of every price and days-to-sell statistic.';

-- A flag is set when any equipment list holds its exact label. The CASE guards keep a value that
-- is not an object (or a list entry that is not an array) from failing the migration.
UPDATE car_offers
SET all_wheel_drive = COALESCE(all_wheel_drive, EXISTS (
        SELECT 1
        FROM jsonb_each(CASE WHEN jsonb_typeof(car_offers.car_extras) = 'object' THEN car_offers.car_extras END) e,
             jsonb_array_elements_text(CASE WHEN jsonb_typeof(e.value) = 'array' THEN e.value END) v(val)
        WHERE LOWER(v.val) = '4x4')),
    new_import = EXISTS (
        SELECT 1
        FROM jsonb_each(CASE WHEN jsonb_typeof(car_offers.car_extras) = 'object' THEN car_offers.car_extras END) e,
             jsonb_array_elements_text(CASE WHEN jsonb_typeof(e.value) = 'array' THEN e.value END) v(val)
        WHERE v.val = 'Нов внос'),
    damaged = EXISTS (
        SELECT 1
        FROM jsonb_each(CASE WHEN jsonb_typeof(car_offers.car_extras) = 'object' THEN car_offers.car_extras END) e,
             jsonb_array_elements_text(CASE WHEN jsonb_typeof(e.value) = 'array' THEN e.value END) v(val)
        WHERE v.val IN ('Катастрофирал', 'На части')),
    car_extras = NULL,
    vin = NULL,
    color = NULL,
    euro_standard = NULL,
    engine_size = NULL,
    category = NULL,
    produced = NULL,
    power_range = NULL;
