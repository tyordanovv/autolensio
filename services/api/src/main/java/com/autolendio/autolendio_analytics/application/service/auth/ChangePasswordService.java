package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.ChangePasswordCommand;
import com.autolendio.autolendio_analytics.application.email.EmailTemplates;
import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidCurrentPasswordException;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.auth.ChangePasswordUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class ChangePasswordService implements ChangePasswordUseCase {

    private final UserQueryPort userQueryPort;
    private final PasswordEncoder passwordEncoder;
    private final EmailNotificationPort emailNotificationPort;
    private final EmailTemplates emailTemplates;
    private final AuthSessionService authSessions;

    @Override
    public void changePassword(ChangePasswordCommand command) {
        User user = userQueryPort.findById(command.userId())
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + command.userId()));

        if (!user.isPasswordValid(command.currentPassword(), passwordEncoder::matches)) {
            throw new InvalidCurrentPasswordException();
        }

        String newHash = passwordEncoder.encode(command.newPassword());
        User updated = userQueryPort.save(user.withNewPassword(newHash));
        // Whoever else is signed in may know the old password: they sign in again. This device stays.
        authSessions.endOtherSessions(updated.getId().value(), command.currentSessionId());

        notifyPasswordChanged(updated);
    }

    private void notifyPasswordChanged(User user) {
        try {
            EmailMessage message = emailTemplates.passwordChanged(
                    user.getEmail().value(), user.getFirstName(), Instant.now()
            );
            emailNotificationPort.send(message);
        } catch (Exception e) {
            log.warn("Password changed for user {} but email notification failed: {}",
                    user.getId().value(), e.getMessage());
        }
    }
}
