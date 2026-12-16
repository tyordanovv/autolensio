package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.ForgotPasswordCommand;
import com.autolendio.autolendio_analytics.application.email.EmailTemplates;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.auth.PasswordResetToken;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.auth.ForgotPasswordUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.PasswordResetTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class ForgotPasswordService implements ForgotPasswordUseCase {

    private final UserQueryPort userQueryPort;
    private final PasswordResetTokenCommandPort tokenCommandPort;
    private final EmailNotificationPort emailNotificationPort;
    private final AppProperties appProperties;
    private final EmailTemplates emailTemplates;

    @Override
    public void forgotPassword(ForgotPasswordCommand command) {
        userQueryPort.findByEmail(command.email()).ifPresent(user -> {
            PasswordResetToken token = PasswordResetToken.create(user.getId().value());
            tokenCommandPort.save(token);
            sendResetEmail(user, token.getToken());
        });
    }

    private void sendResetEmail(User user, String rawToken) {
        try {
            String link = appProperties.frontendUrlFor(user) + "/reset-password?token=" + rawToken;
            EmailMessage message = emailTemplates.passwordResetRequest(
                    user.getEmail().value(), user.getFirstName(), link);
            emailNotificationPort.send(message);
            log.info("Password reset email dispatched: userId={}", user.getId().value());
        } catch (Exception e) {
            log.warn("Password reset token created but email notification failed: userId={}, error={}",
                    user.getId().value(), e.getMessage());
        }
    }
}
