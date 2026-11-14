package com.autolendio.autolendio_analytics.domain.model.auth;

/** Outcome of handing a Google ID token to the backend. */
public sealed interface GoogleSignInResult {

    /** What this sign-in did to the account, so the client can tell the user. */
    enum AccountLink {
        /** The account was already linked to this Google account. */
        ALREADY_LINKED,
        /** An existing, verified account was linked to Google just now; its password still works. */
        LINKED,
        /**
         * An unverified account was linked just now: Google verified the email, and the password set
         * at registration was removed because nobody had proven they own the inbox.
         */
        LINKED_AND_VERIFIED
    }

    /** The Google account belongs to an existing user, who is now signed in. */
    record Authenticated(AuthResult auth, AccountLink link) implements GoogleSignInResult {
    }

    /**
     * No account yet. Google cannot supply what registration needs (phone, dealership, terms
     * acceptance), so the client collects it and completes with {@code signupToken}, a short-lived
     * signed copy of the verified identity — the Google token itself is never trusted twice.
     */
    record RegistrationRequired(String signupToken, String email, String firstName, String lastName)
            implements GoogleSignInResult {
    }
}
