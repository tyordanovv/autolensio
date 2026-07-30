package com.autolendio.autolendio_analytics.domain.port.out.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.EmailVerificationToken;

import java.util.Optional;

public interface EmailVerificationTokenQueryPort {
    Optional<EmailVerificationToken> findByToken(String token);
    Optional<EmailVerificationToken> findLatestByUserId(String userId);
}
