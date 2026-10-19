package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.domain.port.in.auth.SendVerificationRemindersUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.lifecycle.SendStorefrontNudgesUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Schedules the automated lifecycle emails. Switched off with {@code app.lifecycle.enabled=false};
 * set that on any machine whose database holds real users but which must not email them (a
 * local copy of production data, for one). Event-driven emails (import finished) are not
 * scheduled and stay on: they answer something the user just did.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "app.lifecycle.enabled", havingValue = "true", matchIfMissing = true)
public class LifecycleEmailJob {

    private final SendVerificationRemindersUseCase verificationReminders;
    private final SendStorefrontNudgesUseCase storefrontNudges;

    @Scheduled(cron = "0 15 * * * *", zone = "Europe/Sofia")
    public void verificationReminders() {
        verificationReminders.sendVerificationReminders();
    }

    /** Mid-morning, when a dealer is at the lot and likely to act on it. */
    @Scheduled(cron = "0 0 10 * * *", zone = "Europe/Sofia")
    public void storefrontNudges() {
        log.info("Storefront nudge run started");
        storefrontNudges.sendStorefrontNudges();
    }
}
