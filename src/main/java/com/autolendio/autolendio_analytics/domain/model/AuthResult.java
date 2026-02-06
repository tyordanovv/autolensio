package com.autolendio.autolendio_analytics.domain.model;

public record AuthResult(
        String token,
        long expiresIn,
        String userId,
        String email
) {}