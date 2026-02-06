package com.autolendio.autolendio_analytics.application.service;

import com.autolendio.autolendio_analytics.application.dto.auth.RegisterUserCommand;
import com.autolendio.autolendio_analytics.domain.exception.EmailAlreadyExistsException;
import com.autolendio.autolendio_analytics.domain.model.User;
import com.autolendio.autolendio_analytics.domain.port.in.RegisterUserUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.UserQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class RegisterUserService implements RegisterUserUseCase {

    private final UserQueryPort userQueryPort;
    private final PasswordEncoder passwordEncoder;

    @Override
    public User register(RegisterUserCommand command) {
        if (userQueryPort.existsByEmail(command.email())) {
            throw new EmailAlreadyExistsException(command.email());
        }

        User user = User.create(
                command.email(),
                passwordEncoder.encode(command.password()),
                command.firstName(),
                command.lastName()
        );

        return userQueryPort.save(user);
    }
}

