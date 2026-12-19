-- The landing page's valuation form asked for an optional phone number that no code ever read.
-- The API no longer accepts it, and the numbers already stored go with the column. If sell-leads
-- are built, they ask for a phone again, with their own consent.
ALTER TABLE consumer_leads DROP COLUMN phone;
