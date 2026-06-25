package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.PasswordResetToken;

import java.util.Optional;

public interface PasswordResetTokenQueryPort {
    Optional<PasswordResetToken> findByToken(String token);
}
