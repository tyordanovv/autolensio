package com.autolendio.autolendio_analytics.application.service;

import com.autolendio.autolendio_analytics.application.dto.auth.RegisterUserCommand;
import com.autolendio.autolendio_analytics.application.email.EmailTemplates;
import com.autolendio.autolendio_analytics.domain.exception.EmailAlreadyExistsException;
import com.autolendio.autolendio_analytics.domain.model.EmailVerificationToken;
import com.autolendio.autolendio_analytics.domain.model.User;
import com.autolendio.autolendio_analytics.domain.port.in.RegisterUserUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.EmailNotificationPort;
import com.autolendio.autolendio_analytics.domain.port.out.EmailVerificationTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class RegisterUserService implements RegisterUserUseCase {

    private final UserQueryPort userQueryPort;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationTokenCommandPort tokenCommandPort;
    private final EmailNotificationPort emailNotificationPort;
    private final AppProperties appProperties;

    @Override
    public void register(RegisterUserCommand command) {
        if (userQueryPort.existsByEmail(command.email())) {
            throw new EmailAlreadyExistsException(command.email());
        }

        User user = User.create(
                command.email(),
                passwordEncoder.encode(command.password()),
                command.firstName(),
                command.lastName()
        );

        User savedUser = userQueryPort.save(user);

        EmailVerificationToken token = EmailVerificationToken.create(savedUser.getId().value());
        tokenCommandPort.save(token);

        sendVerificationEmail(savedUser, token.getToken());
    }

    private void sendVerificationEmail(User user, String rawToken) {
        try {
            String link = appProperties.frontendUrl() + "/verify-email?token=" + rawToken;
            emailNotificationPort.send(
                    EmailTemplates.emailVerification(user.getEmail().value(), user.getFirstName(), link));
            log.info("Verification email dispatched: userId={}", user.getId().value());
        } catch (Exception e) {
            log.warn("User registered but verification email failed: userId={}, error={}",
                    user.getId().value(), e.getMessage());
        }
    }
}
