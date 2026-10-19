package com.autolendio.autolendio_analytics.domain.model.auth;

public record AuthResult(
        String token,
        long expiresIn,
        String userId,
        String email,
        /** Lets the frontend route to /dealers or /carriers right after login, with no extra profile call. */
        User.AccountType accountType,
        /**
         * Where the app should land the user next, when the backend knows better than a default —
         * set only by email verification (straight to the garage that is loading, or to the
         * import dialog). Null means "the app's default page".
         */
        String nextPath
) {
    public AuthResult(String token, long expiresIn, String userId, String email, User.AccountType accountType) {
        this(token, expiresIn, userId, email, accountType, null);
    }
}
