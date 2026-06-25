package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.PasswordResetToken;

public interface PasswordResetTokenCommandPort {
    PasswordResetToken save(PasswordResetToken token);
}
