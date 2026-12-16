package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.ResetPasswordCommand;
import com.autolendio.autolendio_analytics.application.email.EmailTemplates;
import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidOrExpiredTokenException;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.auth.PasswordResetToken;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.auth.ResetPasswordUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.PasswordResetTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.PasswordResetTokenQueryPort;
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
public class ResetPasswordService implements ResetPasswordUseCase {

    private final PasswordResetTokenQueryPort tokenQueryPort;
    private final PasswordResetTokenCommandPort tokenCommandPort;
    private final UserQueryPort userQueryPort;
    private final PasswordEncoder passwordEncoder;
    private final EmailNotificationPort emailNotificationPort;
    private final EmailTemplates emailTemplates;
    private final AuthSessionService authSessions;

    @Override
    public void resetPassword(ResetPasswordCommand command) {
        PasswordResetToken token = tokenQueryPort.findByToken(command.token())
                .filter(PasswordResetToken::isValid)
                .orElseThrow(InvalidOrExpiredTokenException::new);

        User user = userQueryPort.findById(token.getUserId())
                .orElseThrow(() -> new UsernameNotFoundException(
                        "User not found for token: " + token.getId().value()));

        String newHash = passwordEncoder.encode(command.newPassword());
        userQueryPort.save(user.withNewPassword(newHash));
        // A reset means the old password can't be trusted: every device signs in again.
        authSessions.endAllSessions(user.getId().value());

        tokenCommandPort.save(token.markUsed());

        notifyPasswordChanged(user);
    }

    private void notifyPasswordChanged(User user) {
        try {
            EmailMessage message = emailTemplates.passwordChanged(
                    user.getEmail().value(), user.getFirstName(), Instant.now());
            emailNotificationPort.send(message);
        } catch (Exception e) {
            log.warn("Password reset succeeded for userId={} but confirmation email failed: {}",
                    user.getId().value(), e.getMessage());
        }
    }
}
