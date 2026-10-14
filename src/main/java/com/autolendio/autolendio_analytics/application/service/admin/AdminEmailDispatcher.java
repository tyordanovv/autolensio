package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmailRecipient;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.port.out.admin.AdminEmailCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.AdminEmailQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Sends an admin email batch on an async thread, recording per-recipient outcome.
 * Kept as a separate bean from AdminEmailService because @Async self-invocation
 * would bypass the Spring proxy.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminEmailDispatcher {

    private static final int MAX_ERROR_MESSAGE_LENGTH = 500;

    private final EmailNotificationPort emailNotificationPort;
    private final AdminEmailCommandPort commandPort;
    private final AdminEmailQueryPort queryPort;
    private final UserQueryPort userQueryPort;
    private final AppProperties appProperties;

    // No @Transactional here: never hold a transaction across SMTP calls.
    // Each markRecipient* call commits on its own, so history reflects live progress.
    @Async
    public void dispatch(String emailId, String subject, String htmlBody) {
        List<AdminEmailRecipient> pending = queryPort.findPendingRecipients(emailId);
        log.info("Dispatching admin email {} to {} recipients", emailId, pending.size());

        // Batch-fetched once up front rather than per recipient inside the loop below.
        Map<String, User> userById = userQueryPort
                .findByIds(pending.stream().map(AdminEmailRecipient::getUserId).toList())
                .stream()
                .collect(Collectors.toMap(user -> user.getId().value(), user -> user, (a, b) -> a));

        for (AdminEmailRecipient recipient : pending) {
            User user = userById.get(recipient.getUserId());
            String body = appendTrackingPixel(
                    EmailPersonalization.html(htmlBody, user), trackingPixelUrl(recipient.getTrackingToken()));
            String unsubscribeToken = user != null ? user.getUnsubscribeToken() : null;
            if (unsubscribeToken != null) {
                body = appendUnsubscribeFooter(body, unsubscribeUrl(unsubscribeToken));
            }
            try {
                emailNotificationPort.sendSync(new EmailMessage(
                        recipient.getRecipientEmail(), EmailPersonalization.text(subject, user), body));
                commandPort.markRecipientSent(recipient.getId(), Instant.now());
            } catch (Exception e) {
                log.warn("Admin email {} failed for recipient {} ({})",
                        emailId, recipient.getId(), recipient.getRecipientEmail(), e);
                commandPort.markRecipientFailed(recipient.getId(), Instant.now(),
                        truncate(failureMessage(e), MAX_ERROR_MESSAGE_LENGTH));
            }
        }
        log.info("Finished dispatching admin email {}", emailId);
    }

    private String trackingPixelUrl(String trackingToken) {
        return appProperties.apiBaseUrl() + "/api/public/email-tracking/" + trackingToken;
    }

    private String unsubscribeUrl(String unsubscribeToken) {
        return appProperties.frontendUrl() + "/email-preferences?token=" + unsubscribeToken;
    }

    static String appendTrackingPixel(String htmlBody, String pixelUrl) {
        String pixelTag = "<img src=\"" + pixelUrl
                + "\" width=\"1\" height=\"1\" alt=\"\" style=\"border:0;height:1px;width:1px;\">";
        int bodyClose = htmlBody.toLowerCase().lastIndexOf("</body>");
        if (bodyClose >= 0) {
            return htmlBody.substring(0, bodyClose) + pixelTag + htmlBody.substring(bodyClose);
        }
        return htmlBody + pixelTag;
    }

    static String appendUnsubscribeFooter(String htmlBody, String unsubscribeUrl) {
        String footer = "<p style=\"margin:24px 0 0;padding:16px 0 0;border-top:1px solid #e5e7eb;"
                + "color:#9ca3af;font-size:12px;text-align:center;font-family:Arial,sans-serif;\">"
                + "<a href=\"" + unsubscribeUrl + "\" style=\"color:#9ca3af;\">Управление на имейл известията / Отписване</a>"
                + "</p>";
        int bodyClose = htmlBody.toLowerCase().lastIndexOf("</body>");
        if (bodyClose >= 0) {
            return htmlBody.substring(0, bodyClose) + footer + htmlBody.substring(bodyClose);
        }
        return htmlBody + footer;
    }

    // SmtpEmailAdapter wraps SMTP errors in a generic RuntimeException; the cause carries the detail.
    private static String failureMessage(Exception e) {
        if (e.getCause() != null && e.getCause().getMessage() != null) {
            return e.getMessage() + ": " + e.getCause().getMessage();
        }
        return e.getMessage();
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
