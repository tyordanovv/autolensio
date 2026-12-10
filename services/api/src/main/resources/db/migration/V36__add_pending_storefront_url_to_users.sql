-- Storefront link a dealer gave on the registration form, held until they verify their
-- email. Registration can't import on the spot: the account is unverified and the import
-- runs as that user, and an unverified signup must not be able to set the scraper off on
-- a mobile.bg storefront. Verification starts the import and clears this column.
--
-- Kept apart from storefront_url on purpose: that column means "a scan of this URL
-- succeeded" and the scraper keys its nightly auto-mapping on it, so it must never hold a
-- link nobody has scanned yet.
ALTER TABLE users ADD COLUMN pending_storefront_url VARCHAR(255);

COMMENT ON COLUMN users.pending_storefront_url IS 'Normalized mobile.bg storefront URL entered at registration, awaiting email verification. Verification starts the import and clears it.';
