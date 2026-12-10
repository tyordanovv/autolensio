package com.autolendio.autolendio_analytics.application.service.lifecycle;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportPhase;
import com.autolendio.autolendio_analytics.application.email.GarageEmailTemplates;
import com.autolendio.autolendio_analytics.application.email.TrackedEmailSender;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.LifecycleEmail;
import com.autolendio.autolendio_analytics.domain.port.in.car.DealerOfferImportUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.lifecycle.SendStorefrontNudgesUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerCarQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.LifecycleEmailLogPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Two nudges for a verified dealer whose garage is still empty (no storefront connected, no
 * import running or failed, no hand-entered cars): the first a day after verification, the
 * second, a personal note asking for the link by reply, three days after the first.
 *
 * <p>The second is off unless {@code app.lifecycle.founder-nudge-enabled} is set, because it
 * promises a person will answer and connect the storefront for them. Without someone reading
 * those replies within a day (and the admin import endpoint to act on them) it does more harm
 * than sending nothing.
 *
 * <p>Keys on {@code email_verified_at}, which is null for anyone verified before it existed, so
 * the first deploy does not nudge the whole existing user base; {@link #MAX_AGE} keeps it to
 * recent signups after that.
 */
@Service
@Slf4j
public class StorefrontNudgeService implements SendStorefrontNudgesUseCase {

    static final Duration FIRST_AFTER = Duration.ofDays(1);
    static final Duration SECOND_AFTER_FIRST = Duration.ofDays(3);
    static final Duration MAX_AGE = Duration.ofDays(14);

    private final UserQueryPort userQueryPort;
    private final DealerOfferImportUseCase dealerOfferImportUseCase;
    private final DealerCarQueryPort dealerCarQueryPort;
    private final LifecycleEmailLogPort logPort;
    private final TrackedEmailSender trackedEmailSender;
    private final GarageEmailTemplates templates;
    private final boolean founderNudgeEnabled;

    public StorefrontNudgeService(
            UserQueryPort userQueryPort,
            DealerOfferImportUseCase dealerOfferImportUseCase,
            DealerCarQueryPort dealerCarQueryPort,
            LifecycleEmailLogPort logPort,
            TrackedEmailSender trackedEmailSender,
            GarageEmailTemplates templates,
            @Value("${app.lifecycle.founder-nudge-enabled:false}") boolean founderNudgeEnabled) {
        this.userQueryPort = userQueryPort;
        this.dealerOfferImportUseCase = dealerOfferImportUseCase;
        this.dealerCarQueryPort = dealerCarQueryPort;
        this.logPort = logPort;
        this.trackedEmailSender = trackedEmailSender;
        this.templates = templates;
        this.founderNudgeEnabled = founderNudgeEnabled;
    }

    @Override
    public void sendStorefrontNudges() {
        Instant now = Instant.now();
        for (User user : userQueryPort.findAll()) {
            if (!isCandidate(user, now)) {
                continue;
            }
            String userId = user.getId().value();
            Optional<Instant> first = logPort.findSentAt(userId, LifecycleEmail.Type.STOREFRONT_NUDGE, "1");
            if (first.isEmpty()) {
                if (!user.getEmailVerifiedAt().isAfter(now.minus(FIRST_AFTER)) && garageIsEmpty(userId)) {
                    trackedEmailSender.send(user, LifecycleEmail.Type.STOREFRONT_NUDGE, "1",
                            templates.storefrontNudge(user.getEmail().value(), firstName(user)));
                }
            } else if (founderNudgeEnabled
                    && !first.get().isAfter(now.minus(SECOND_AFTER_FIRST))
                    && garageIsEmpty(userId)) {
                trackedEmailSender.send(user, LifecycleEmail.Type.STOREFRONT_NUDGE, "2",
                        templates.founderNudge(user.getEmail().value(), firstName(user)));
            }
        }
    }

    static boolean isCandidate(User user, Instant now) {
        return !user.isCarrier()
                && user.isActive()
                && user.isEmailVerified()
                && user.isServiceNotifications()
                && user.getEmailVerifiedAt() != null
                && user.getEmailVerifiedAt().isAfter(now.minus(MAX_AGE))
                && user.getStorefrontUrl() == null
                && user.getPendingStorefrontUrl() == null;
    }

    /** Nothing connected, nothing in progress, nothing already failed (that dealer got the failure email). */
    private boolean garageIsEmpty(String userId) {
        DealerImportPhase phase = dealerOfferImportUseCase.getImportStatus(userId).status();
        return phase == DealerImportPhase.NONE
                && !logPort.existsForUser(userId, LifecycleEmail.Type.IMPORT_FAILED)
                && dealerOfferImportUseCase.getImportedOffers(userId).isEmpty()
                && dealerCarQueryPort.findByUserId(userId).isEmpty();
    }

    private static String firstName(User user) {
        return user.getFirstName() == null ? "" : user.getFirstName().trim();
    }
}
