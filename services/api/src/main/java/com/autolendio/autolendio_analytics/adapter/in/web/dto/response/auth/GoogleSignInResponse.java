package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.GoogleSignInResult;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * {@code POST /api/auth/google}. Either {@code status = AUTHENTICATED} with {@code auth} (the same
 * shape as a password login) and {@code account_link} (what this sign-in did to the account, so the
 * app can tell the dealer), or {@code status = REGISTRATION_REQUIRED} with a signup token and what
 * Google told us, to pre-fill the completion form.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record GoogleSignInResponse(
        Status status,
        AuthResponse auth,
        GoogleSignInResult.AccountLink account_link,
        String signup_token,
        String email,
        String first_name,
        String last_name
) {
    public enum Status { AUTHENTICATED, REGISTRATION_REQUIRED }

    public static GoogleSignInResponse authenticated(AuthResponse auth, GoogleSignInResult.AccountLink link) {
        return new GoogleSignInResponse(Status.AUTHENTICATED, auth, link, null, null, null, null);
    }

    public static GoogleSignInResponse registrationRequired(String signupToken, String email,
                                                            String firstName, String lastName) {
        return new GoogleSignInResponse(Status.REGISTRATION_REQUIRED, null, null, signupToken, email, firstName, lastName);
    }
}
