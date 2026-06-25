package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.EmailVerificationToken;

public interface EmailVerificationTokenCommandPort {
    EmailVerificationToken save(EmailVerificationToken token);
}
