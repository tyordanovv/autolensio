package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.email.EmailTemplates;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.infrastructure.mail.NotificationProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Notifies the internal team whenever a new user registers.
 * A failure here must never fail the registration itself.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RegistrationNotificationSender {

    private final EmailNotificationPort emailNotificationPort;
    private final NotificationProperties notificationProperties;
    private final EmailTemplates emailTemplates;

    public void notifyTeam(User user) {
        for (String recipient : notificationProperties.newRegistrationRecipients()) {
            try {
                emailNotificationPort.send(emailTemplates.newRegistrationAlert(recipient, user));
            } catch (Exception e) {
                log.warn("New-registration alert failed to send: recipient={}, userId={}, error={}",
                        recipient, user.getId().value(), e.getMessage());
            }
        }
    }
}
