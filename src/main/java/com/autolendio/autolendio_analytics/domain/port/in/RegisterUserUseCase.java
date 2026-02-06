package com.autolendio.autolendio_analytics.domain.port.in;

import com.autolendio.autolendio_analytics.application.dto.auth.RegisterUserCommand;
import com.autolendio.autolendio_analytics.domain.model.User;

public interface RegisterUserUseCase {
    User register(RegisterUserCommand command);
}
