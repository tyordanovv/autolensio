package com.autolendio.autolendio_analytics.domain.model.auth;

/**
 * Who a verified Google ID token says the caller is. Only built from a token whose signature,
 * audience, issuer and expiry checked out and whose email Google has verified.
 *
 * @param subject    Google's stable account id ({@code sub}); never reused, unlike an email
 * @param givenName  may be null — not every Google account has one
 * @param familyName may be null
 */
public record GoogleIdentity(String subject, String email, String givenName, String familyName) {
    public GoogleIdentity {
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("Google subject is required");
        }
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Google email is required");
        }
    }
}
