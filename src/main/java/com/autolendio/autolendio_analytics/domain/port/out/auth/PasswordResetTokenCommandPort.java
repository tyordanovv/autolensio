package com.autolendio.autolendio_analytics.domain.port.out.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.PasswordResetToken;

public interface PasswordResetTokenCommandPort {
    PasswordResetToken save(PasswordResetToken token);
}
