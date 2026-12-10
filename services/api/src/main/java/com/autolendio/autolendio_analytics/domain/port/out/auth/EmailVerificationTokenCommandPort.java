package com.autolendio.autolendio_analytics.domain.port.out.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.EmailVerificationToken;

public interface EmailVerificationTokenCommandPort {
    EmailVerificationToken save(EmailVerificationToken token);
}
