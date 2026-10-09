-- Account type distinguishes car dealers (the original audience) from transport carriers —
-- the platform's first non-dealer role. Every existing account becomes DEALER so nothing
-- about today's users or their access changes.
ALTER TABLE users ADD COLUMN account_type VARCHAR(20) NOT NULL DEFAULT 'DEALER';
ALTER TABLE users ADD COLUMN company_name VARCHAR(255);
ALTER TABLE users ADD COLUMN company_city VARCHAR(100);
ALTER TABLE users ADD COLUMN company_eik VARCHAR(20);
ALTER TABLE users ADD COLUMN carrier_verified BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_users_account_type ON users(account_type);

COMMENT ON COLUMN users.account_type IS 'DEALER or CARRIER. Gates which part of the app — and which API endpoints, via ROLE_DEALER/ROLE_CARRIER — the account can reach.';
COMMENT ON COLUMN users.company_name IS 'Transport company name, captured for CARRIER accounts at registration. NULL for dealers, whose equivalent is dealership_name.';
COMMENT ON COLUMN users.company_city IS 'Carrier company city. NULL for dealers, whose equivalent is dealership_city.';
COMMENT ON COLUMN users.company_eik IS 'Bulgarian company registration number (ЕИК). Optional even for carriers.';
COMMENT ON COLUMN users.carrier_verified IS 'Set by an admin after checking a carrier company (ЕИК + phone call). Unverified carriers can still publish trips, labeled accordingly wherever a dealer sees them.';
