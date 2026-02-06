package com.autolendio.autolendio_analytics.domain.port.in;

import com.autolendio.autolendio_analytics.application.dto.auth.AuthenticateUserCommand;
import com.autolendio.autolendio_analytics.domain.model.AuthResult;

public interface AuthenticateUserUseCase {
    AuthResult authenticate(AuthenticateUserCommand command);
}
