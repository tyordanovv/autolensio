package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.RegisterUserCommand;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailAlreadyExistsException;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.auth.RegisterUserUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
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
    private final VerificationEmailSender verificationEmailSender;
    private final RegistrationNotificationSender registrationNotificationSender;

    @Override
    public void register(RegisterUserCommand command) {
        if (userQueryPort.existsByEmail(command.email())) {
            throw new EmailAlreadyExistsException(command.email());
        }

        User user = User.create(
                command.email(),
                passwordEncoder.encode(command.password()),
                command.firstName(),
                command.lastName(),
                command.phone(),
                command.officialDealer(),
                command.officialDealer() ? command.dealershipName() : null,
                command.officialDealer() ? command.dealershipCity() : null
        );

        User savedUser = userQueryPort.save(user);

        verificationEmailSender.issueAndSend(savedUser);
        registrationNotificationSender.notifyTeam(savedUser);
    }
}
