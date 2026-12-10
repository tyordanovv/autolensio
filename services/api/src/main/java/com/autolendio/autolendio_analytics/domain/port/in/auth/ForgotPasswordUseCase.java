package com.autolendio.autolendio_analytics.domain.port.in.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.ForgotPasswordCommand;

public interface ForgotPasswordUseCase {
    void forgotPassword(ForgotPasswordCommand command);
}
