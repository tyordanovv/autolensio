package com.autolendio.autolendio_analytics.application.service;

import com.autolendio.autolendio_analytics.application.dto.consumer.SellValuationCommand;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.application.email.ConsumerReportEmailTemplates;
import com.autolendio.autolendio_analytics.domain.model.ConsumerLead;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import com.autolendio.autolendio_analytics.domain.port.in.RequestSellValuationUseCase;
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
 * consumers and dealers always see numbers derived under identical rules.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ConsumerValuationService implements RequestSellValuationUseCase {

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
    public void requestSellValuation(SellValuationCommand command) {
        Instant now = Instant.now();
        Optional<ConsumerLead> existing = leadQueryPort.find(command.email(), ConsumerLead.Intent.SELL);
        boolean withinCooldown = existing
                .map(ConsumerLead::getLastRequestedAt)
                .filter(last -> last.isAfter(now.minus(RESEND_COOLDOWN)))
                .isPresent();

        leadCommandPort.save(toLead(command, existing.orElse(null), now));

        if (withinCooldown) {
            log.info("Sell-valuation re-requested within cooldown, skipping email: {}", command.email());
            return;
        }

        ConfigStatsView specStats = statsFor(specFilter(command));
        ConfigStatsView modelStats = statsFor(modelFilter(command));
        emailPort.send(emailTemplates.sellValuationReport(command, specStats, modelStats));
        log.info("Sell-valuation report queued for {} ({} {} {})",
                command.email(), command.make(), command.model(), command.generation());
    }

    private ConfigStatsView statsFor(CarOfferFilterQuery filter) {
        return calculator.overallStats(
                analyticsQueryPort.findSoldOffers(filter),
                analyticsQueryPort.findActiveOffers(filter));
    }

    /** Cars like the user's: same fuel/drivetrain, year ± window, km ± window. */
    private static CarOfferFilterQuery specFilter(SellValuationCommand c) {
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
    private static CarOfferFilterQuery modelFilter(SellValuationCommand c) {
        return CarOfferFilterQuery.builder()
                .make(c.make())
                .model(c.model())
                .generation(c.generation())
                .build();
    }

    private static ConsumerLead toLead(SellValuationCommand c, ConsumerLead existing, Instant now) {
        return ConsumerLead.builder()
                .email(c.email())
                .intent(ConsumerLead.Intent.SELL)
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
