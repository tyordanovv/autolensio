-- Dedicated delist-date column for sold offers.
--
-- days-to-sell must be computed from (delisted_at - listing_created_at), never from
-- updated_at: updated_at is a generic audit column and moves whenever any process
-- touches the row.
--
-- Lifecycle contract (enforced by the scraper, autolensio-scraper/database.py):
--   * set to CURRENT_DATE when is_for_sale flips true -> false, only if currently NULL
--   * cleared back to NULL when a delisted offer is revived (false -> true),
--     so each sale cycle carries exactly one delist date
ALTER TABLE car_offers ADD COLUMN delisted_at date;

-- Backfill from updated_at. Verified against the scraper: mark_inactive() is the only
-- writer that flips is_for_sale to false and it sets updated_at = NOW() at that moment,
-- and no other process had updated sold rows before this migration (the all_wheel_drive
-- standardization job was fixed to stop bumping updated_at BEFORE its first production
-- run). Rows revived and re-delisted before this migration keep only their latest
-- delist date, which is the correct one.
UPDATE car_offers
SET delisted_at = updated_at::date
WHERE is_for_sale = false
  AND delisted_at IS NULL;

-- Partial index for the 90-day sold windows used by all analytics queries.
CREATE INDEX idx_car_offers_delisted_at ON car_offers (delisted_at)
    WHERE is_for_sale = false;
