package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.email.EmailTemplates;
import com.autolendio.autolendio_analytics.domain.model.auth.EmailVerificationToken;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.EmailVerificationTokenCommandPort;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class VerificationEmailSender {

    private final EmailVerificationTokenCommandPort tokenCommandPort;
    private final EmailNotificationPort emailNotificationPort;
    private final AppProperties appProperties;
    private final EmailTemplates emailTemplates;

    public void issueAndSend(User user) {
        EmailVerificationToken token = EmailVerificationToken.create(user.getId().value());
        tokenCommandPort.save(token);

        try {
            String link = appProperties.frontendUrl() + "/verify-email?token=" + token.getToken();
            emailNotificationPort.send(
                    emailTemplates.emailVerification(user.getEmail().value(), user.getFirstName(), link));
            log.info("Verification email dispatched: userId={}", user.getId().value());
        } catch (Exception e) {
            log.warn("Verification email failed to send: userId={}, error={}",
                    user.getId().value(), e.getMessage());
        }
    }
}
