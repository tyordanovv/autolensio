package com.autolendio.autolendio_analytics.domain.port.in.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.RegisterUserCommand;

public interface RegisterUserUseCase {
    void register(RegisterUserCommand command);
}
