package com.autolendio.autolendio_analytics.application.service.consumer;

import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerValuationCommand;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.application.email.ConsumerReportEmailTemplates;
import com.autolendio.autolendio_analytics.application.service.analytics.ConfigStatsFactory;
import com.autolendio.autolendio_analytics.application.service.analytics.SoldCarAnalyticsCalculator;
import com.autolendio.autolendio_analytics.domain.model.ConsumerLead;
import com.autolendio.autolendio_analytics.domain.model.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import com.autolendio.autolendio_analytics.domain.port.in.ConsumerValuationUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.CarOfferModelAnalyticsQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.ConsumerLeadCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.ConsumerLeadQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.EmailNotificationPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;


/**
 * Public-facing valuation flow: no account, no quota — the lead itself is the value
 * exchanged for the report. The report reuses the exact same stats pipeline as the
 * dealer analytics ({@link SoldCarAnalyticsCalculator} + ConfigStatsFactory), so
 * consumers and dealers always see numbers derived under identical rules. Sellers
 * and buyers get the same numbers with intent-specific framing.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ConsumerValuationService implements ConsumerValuationUseCase {

    /** One report per address per window — keeps the open endpoint from spamming inboxes. */
    private static final Duration RESEND_COOLDOWN = Duration.ofMinutes(15);
    /** Same-spec scope widens the exact year/km so thin configurations still yield stats. */
    private static final int YEAR_WINDOW = 1;
    private static final int KM_WINDOW = 25_000;

    private final ConsumerLeadQueryPort leadQueryPort;
    private final ConsumerLeadCommandPort leadCommandPort;
    private final CarOfferModelAnalyticsQueryPort analyticsQueryPort;
    private final SoldCarAnalyticsCalculator calculator;
    private final ConsumerReportEmailTemplates emailTemplates;
    private final EmailNotificationPort emailPort;

    @Override
    public void requestSellValuation(ConsumerValuationCommand command) {
        handle(command, ConsumerLead.Intent.SELL);
    }

    @Override
    public void requestBuyValuation(ConsumerValuationCommand command) {
        handle(command, ConsumerLead.Intent.BUY);
    }

    private void handle(ConsumerValuationCommand command, ConsumerLead.Intent intent) {
        Instant now = Instant.now();
        Optional<ConsumerLead> existing = leadQueryPort.find(command.email(), intent);
        boolean withinCooldown = existing
                .map(ConsumerLead::getLastRequestedAt)
                .filter(last -> last.isAfter(now.minus(RESEND_COOLDOWN)))
                .isPresent();

        leadCommandPort.save(toLead(command, intent, existing.orElse(null), now));

        if (withinCooldown) {
            log.info("{} valuation re-requested within cooldown, skipping email: {}", intent, command.email());
            return;
        }

        ConfigStatsView specStats = statsFor(specFilter(command));
        ConfigStatsView modelStats = statsFor(modelFilter(command));
        EmailMessage report = intent == ConsumerLead.Intent.SELL
                ? emailTemplates.sellValuationReport(command, specStats, modelStats)
                : emailTemplates.buyValuationReport(command, specStats, modelStats);
        emailPort.send(report);
        log.info("{} valuation report queued for {} ({} {} {})",
                intent, command.email(), command.make(), command.model(), command.generation());
    }

    private ConfigStatsView statsFor(CarOfferFilterQuery filter) {
        return calculator.overallStats(
                analyticsQueryPort.findSoldOffers(filter),
                analyticsQueryPort.findActiveOffers(filter));
    }

    /** Cars like the user's: same fuel/drivetrain, year ± window, km ± window. */
    private static CarOfferFilterQuery specFilter(ConsumerValuationCommand c) {
        return CarOfferFilterQuery.builder()
                .make(c.make())
                .model(c.model())
                .generation(c.generation())
                .engine(c.fuel())
                .allWheelDrive(c.allWheelDrive())
                .minYear(c.year() - YEAR_WINDOW)
                .maxYear(c.year() + YEAR_WINDOW)
                .minKm(c.km() != null ? Math.max(0, c.km() - KM_WINDOW) : null)
                .maxKm(c.km() != null ? c.km() + KM_WINDOW : null)
                .build();
    }

    /** Whole-generation market context, and the fallback when the spec slice is too thin. */
    private static CarOfferFilterQuery modelFilter(ConsumerValuationCommand c) {
        return CarOfferFilterQuery.builder()
                .make(c.make())
                .model(c.model())
                .generation(c.generation())
                .build();
    }

    private static ConsumerLead toLead(ConsumerValuationCommand c,
                                       ConsumerLead.Intent intent,
                                       ConsumerLead existing,
                                       Instant now) {
        return ConsumerLead.builder()
                .email(c.email())
                .intent(intent)
                // a repeat submission without phone must not erase one we already have
                .phone(c.phone() != null && !c.phone().isBlank()
                        ? c.phone()
                        : existing != null ? existing.getPhone() : null)
                .make(c.make())
                .model(c.model())
                .generation(c.generation())
                .fuel(c.fuel())
                .allWheelDrive(c.allWheelDrive())
                .year(c.year())
                .km(c.km())
                .requestCount(existing != null ? existing.getRequestCount() + 1 : 1)
                .createdAt(existing != null ? existing.getCreatedAt() : now)
                .lastRequestedAt(now)
                .build();
    }
}
