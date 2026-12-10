ALTER TABLE dealer_cars ADD COLUMN purchase_price INTEGER;

COMMENT ON COLUMN dealer_cars.purchase_price IS 'Dealer''s total acquisition cost (purchase price plus import duties, VAT, transport, etc.), optional';
