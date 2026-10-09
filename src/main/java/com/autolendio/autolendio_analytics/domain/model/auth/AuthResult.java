package com.autolendio.autolendio_analytics.domain.model.auth;

public record AuthResult(
        String token,
        long expiresIn,
        String userId,
        String email,
        /** Lets the frontend route to /dealers or /carriers right after login, with no extra profile call. */
        User.AccountType accountType
) {}
