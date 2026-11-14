-- Google sign-in.
--
-- google_subject is Google's stable account id (the ID token's "sub"), the identity a Google
-- login is matched on. Email is only the fallback for linking an existing password account the
-- first time it signs in with Google: an address can change hands, "sub" never does.
--
-- password_hash becomes optional: an account created through Google has no password until the
-- dealer sets one through "forgot password".
ALTER TABLE users ALTER COLUMN password_hash DROP NOT NULL;

ALTER TABLE users ADD COLUMN google_subject VARCHAR(255);

CREATE UNIQUE INDEX ux_users_google_subject ON users (google_subject) WHERE google_subject IS NOT NULL;
