package com.autolendio.autolendio_analytics.domain.port.in;

import com.autolendio.autolendio_analytics.application.dto.auth.VerifyEmailCommand;
import com.autolendio.autolendio_analytics.domain.model.AuthResult;

public interface VerifyEmailUseCase {
    AuthResult verifyEmail(VerifyEmailCommand command);
}
