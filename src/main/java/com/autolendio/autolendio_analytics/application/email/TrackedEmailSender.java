package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.system.LifecycleEmail;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.LifecycleEmailLogPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * The single path every automated email to a user goes through. In order, it refuses to send
 * when the user opted out of the email's category, when this exact email
 * ({@code type + dedupeKey}) already went out, or when a SERVICE email would exceed the weekly
 * cap; then it personalizes, sends synchronously, and logs the send.
 *
 * <p>The cap exists because a pilot dealer who gets four onboarding emails in a week stops
 * reading all of them. Transactional mail is never capped — it answers something the user did.
 *
 * <p>Never throws: callers are schedulers and event listeners, and one failed send must not stop
 * the rest of a batch. A failed send is not logged, so the next run retries it.
 */
@Component
@Slf4j
public class TrackedEmailSender {

    private static final Duration CAP_WINDOW = Duration.ofDays(7);

    private final EmailNotificationPort emailNotificationPort;
    private final LifecycleEmailLogPort logPort;
    private final EmailContext ctx;
    private final int maxServicePerWeek;

    public TrackedEmailSender(
            EmailNotificationPort emailNotificationPort,
            LifecycleEmailLogPort logPort,
            EmailContext ctx,
            @Value("${app.lifecycle.max-service-emails-per-week:2}") int maxServicePerWeek) {
        this.emailNotificationPort = emailNotificationPort;
        this.logPort = logPort;
        this.ctx = ctx;
        this.maxServicePerWeek = maxServicePerWeek;
    }

    /** @return whether the email was sent */
    public boolean send(User user, LifecycleEmail.Type type, String dedupeKey, EmailMessage message) {
        String userId = user.getId().value();
        if (!EmailDelivery.consented(message.category(), user.isServiceNotifications(), user.isMarketingConsent())) {
            log.debug("Skipping {} for user {}: opted out of {}", type, userId, message.category());
            return false;
        }
        if (logPort.findSentAt(userId, type, dedupeKey).isPresent()) {
            return false;
        }
        if (message.category() == EmailCategory.SERVICE
                && logPort.countSince(userId, EmailCategory.SERVICE, Instant.now().minus(CAP_WINDOW)) >= maxServicePerWeek) {
            log.info("Skipping {} for user {}: weekly service-email cap reached", type, userId);
            return false;
        }

        LifecycleEmail entry = LifecycleEmail.create(userId, type, dedupeKey, message.category());
        try {
            emailNotificationPort.sendSync(
                    EmailDelivery.forRecipient(message, ctx, user.getUnsubscribeToken(), entry.getTrackingToken()));
            logPort.save(entry);
            log.info("Sent {} ({}) to user {}", type, dedupeKey, userId);
            return true;
        } catch (RuntimeException e) {
            log.warn("Failed to send {} ({}) to user {}: {}", type, dedupeKey, userId, e.getMessage());
            return false;
        }
    }
}
