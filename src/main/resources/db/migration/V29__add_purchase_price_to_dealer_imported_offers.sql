ALTER TABLE dealer_imported_offers ADD COLUMN purchase_price INTEGER;

COMMENT ON COLUMN dealer_imported_offers.purchase_price IS 'Dealer''s own acquisition-cost note (purchase price plus import duties, VAT, transport, etc.) for this imported offer. Dealer-owned: never written by the import job, so a re-import never touches it.';
