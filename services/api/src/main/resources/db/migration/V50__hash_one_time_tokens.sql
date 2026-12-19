-- Password-reset and email-verification tokens are kept as the hex SHA-256 of the token, like
-- refresh tokens (V44): a copy of these tables no longer lets anyone set a password or verify an
-- address. The link in the email still carries the token itself; the API hashes what it receives
-- before looking it up (TokenHash). Hashing the stored values in place keeps every link already
-- sent working.
UPDATE password_reset_tokens SET token = encode(sha256(convert_to(token, 'UTF8')), 'hex');
UPDATE email_verification_tokens SET token = encode(sha256(convert_to(token, 'UTF8')), 'hex');
