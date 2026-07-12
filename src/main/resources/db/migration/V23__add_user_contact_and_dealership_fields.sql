-- Registration now collects a phone number and, for official dealerships,
-- the dealership identity. Country is per-user market scoping; the platform
-- currently only operates in Bulgaria so everyone (including existing rows)
-- is stamped BG.
ALTER TABLE users ADD COLUMN phone VARCHAR(30);
ALTER TABLE users ADD COLUMN country VARCHAR(2) NOT NULL DEFAULT 'BG';
ALTER TABLE users ADD COLUMN is_official_dealer BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE users ADD COLUMN dealership_name VARCHAR(255);
ALTER TABLE users ADD COLUMN dealership_city VARCHAR(100);
