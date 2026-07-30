package com.autolendio.autolendio_analytics.domain.model.auth;

public record AuthResult(
        String token,
        long expiresIn,
        String userId,
        String email
) {}