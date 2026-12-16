package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.email.EmailTemplates;
import com.autolendio.autolendio_analytics.application.email.TrackedEmailSender;
import com.autolendio.autolendio_analytics.domain.model.auth.EmailVerificationToken;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.LifecycleEmail;
import com.autolendio.autolendio_analytics.domain.port.in.auth.SendVerificationRemindersUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.EmailVerificationTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.LifecycleEmailLogPort;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Two reminders for registrations that never verified: one a day after signing up, a second at
 * three days (and at least two days after the first), each with a fresh 24-hour link. Then we
 * stop — the second email says so.
 *
 * <p>Only registrations from the last week are chased. Besides being pointless for a signup
 * abandoned a month ago, the window keeps the first deploy from emailing every unverified
 * account the database has ever collected.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class VerificationReminderService implements SendVerificationRemindersUseCase {

    static final Duration FIRST_AFTER = Duration.ofHours(24);
    static final Duration SECOND_AFTER = Duration.ofHours(72);
    static final Duration MIN_GAP = Duration.ofHours(48);
    static final Duration MAX_AGE = Duration.ofDays(7);

    private final UserQueryPort userQueryPort;
    private final EmailVerificationTokenCommandPort tokenCommandPort;
    private final LifecycleEmailLogPort logPort;
    private final TrackedEmailSender trackedEmailSender;
    private final EmailTemplates emailTemplates;
    private final AppProperties appProperties;

    @Override
    public void sendVerificationReminders() {
        Instant now = Instant.now();
        int sent = 0;
        // findAll is fine at pilot scale; swap for a "unverified since" query if users grow.
        for (User user : userQueryPort.findAll()) {
            if (user.isEmailVerified() || user.getCreatedAt() == null
                    || user.getCreatedAt().isBefore(now.minus(MAX_AGE))) {
                continue;
            }
            String userId = user.getId().value();
            Optional<Instant> first = logPort.findSentAt(userId, LifecycleEmail.Type.VERIFICATION_REMINDER, "1");
            if (first.isEmpty()) {
                if (!user.getCreatedAt().isAfter(now.minus(FIRST_AFTER)) && send(user, 1)) {
                    sent++;
                }
            } else if (!user.getCreatedAt().isAfter(now.minus(SECOND_AFTER))
                    && !first.get().isAfter(now.minus(MIN_GAP))
                    && logPort.findSentAt(userId, LifecycleEmail.Type.VERIFICATION_REMINDER, "2").isEmpty()
                    && send(user, 2)) {
                sent++;
            }
        }
        if (sent > 0) {
            log.info("Sent {} verification reminders", sent);
        }
    }

    private boolean send(User user, int reminderNumber) {
        EmailVerificationToken token = EmailVerificationToken.create(user.getId().value());
        tokenCommandPort.save(token);
        String link = appProperties.frontendUrlFor(user) + "/verify-email?token=" + token.getToken();
        return trackedEmailSender.send(user, LifecycleEmail.Type.VERIFICATION_REMINDER, String.valueOf(reminderNumber),
                emailTemplates.verificationReminder(user, link, reminderNumber));
    }
}
