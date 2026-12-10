package com.autolendio.autolendio_analytics.domain.port.out.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.PasswordResetToken;

import java.util.Optional;

public interface PasswordResetTokenQueryPort {
    Optional<PasswordResetToken> findByToken(String token);
}
