package com.autolendio.autolendio_analytics.domain.port.in.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.AuthenticateUserCommand;
import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;

public interface AuthenticateUserUseCase {
    AuthResult authenticate(AuthenticateUserCommand command);
}
