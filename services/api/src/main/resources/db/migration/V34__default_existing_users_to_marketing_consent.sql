-- Registration now defaults the marketing-consent checkbox to checked (opt-out, not opt-in), so
-- new signups start at true unless the user unchecks it. Bring existing accounts in line with
-- that same default rather than leaving them stranded at the old opt-in-only false — they can
-- still opt out at any time via PATCH /api/users/me/email-preferences or the unsubscribe link.
UPDATE users
SET marketing_consent = TRUE,
    marketing_consent_updated_at = now()
WHERE marketing_consent = FALSE;

COMMENT ON COLUMN users.marketing_consent IS 'Opt-in to marketing/campaign emails. Defaults true (registration checkbox starts checked); existing users were backfilled to true in V34. Set via PATCH /api/users/me/email-preferences or the public token-based unsubscribe page.';
