package com.autolendio.autolendio_analytics.application.service;

import com.autolendio.autolendio_analytics.application.dto.auth.AuthenticateUserCommand;
import com.autolendio.autolendio_analytics.domain.exception.AuthenticationException;
import com.autolendio.autolendio_analytics.domain.exception.EmailNotVerifiedException;
import com.autolendio.autolendio_analytics.domain.model.User;
import com.autolendio.autolendio_analytics.domain.model.AuthResult;
import com.autolendio.autolendio_analytics.domain.port.in.AuthenticateUserUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthenticateUserService implements AuthenticateUserUseCase {

    private final UserQueryPort userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Override
    public AuthResult authenticate(AuthenticateUserCommand command) {
        User user = userRepository.findByEmail(command.email())
                .orElseThrow(() -> new AuthenticationException("Invalid credentials"));

        if (!passwordEncoder.matches(command.password(), user.getPasswordHash().value())) {
            throw new AuthenticationException("Invalid credentials");
        }

        if (!user.isActive()) {
            throw new EmailNotVerifiedException();
        }

        user = userRepository.save(user.withLastLogin());

        String token = jwtTokenProvider.generateToken(user);

        return new AuthResult(
                token,
                jwtTokenProvider.getExpirationTime(),
                user.getId().value(),
                user.getEmail().value()
        );
    }
}