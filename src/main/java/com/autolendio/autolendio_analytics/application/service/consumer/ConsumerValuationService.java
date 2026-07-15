package com.autolendio.autolendio_analytics.application.service.consumer;

import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerValuationCommand;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.application.email.ConsumerReportEmailTemplates;
import com.autolendio.autolendio_analytics.application.service.analytics.ConfigStatsFactory;
import com.autolendio.autolendio_analytics.application.service.analytics.SoldCarAnalyticsCalculator;
import com.autolendio.autolendio_analytics.domain.model.ConsumerLead;
import com.autolendio.autolendio_analytics.domain.model.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;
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
    /**
     * Power tolerance around the entered PS. Scraped {@code car_offers.ps} is rounded noise
     * (a true 255 is often logged 250/260), so we match a band, not an exact value. Relative
     * with an absolute floor: ±10% but never tighter than ±15 — wide enough to absorb rounding
     * at low power, still narrow enough to keep 600 PS variants apart from 150 PS ones.
     */
    private static final int PS_FLOOR = 15;
    private static final double PS_RELATIVE = 0.10;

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

        // Prefer cars matching the entered PS band; if that slice is too thin to trust, drop the
        // PS constraint (and tell the user we did — psRelaxed). Without a PS the primary slice is
        // simply the same-spec (fuel/4x4/year/km) window as before.
        ConfigStatsView primary = statsFor(specFilter(command));
        boolean psRelaxed = false;
        if (command.ps() != null) {
            ConfigStatsView psSpec = statsFor(psSpecFilter(command));
            if (reliable(psSpec)) {
                primary = psSpec;
            } else {
                psRelaxed = true;
            }
        }

        ConfigStatsView modelStats = statsFor(modelFilter(command));

        EmailMessage report = intent == ConsumerLead.Intent.SELL
                ? emailTemplates.sellValuationReport(command, primary, modelStats, psRelaxed)
                : emailTemplates.buyValuationReport(command, primary, modelStats, psRelaxed);
        emailPort.send(report);
        log.info("{} valuation report queued for {} ({} {} {})",
                intent, command.email(), command.make(), command.model(), command.generation());
    }

    private ConfigStatsView statsFor(CarOfferFilterQuery filter) {
        return calculator.overallStats(
                analyticsQueryPort.findSoldOffers(filter),
                analyticsQueryPort.findActiveOffers(filter));
    }

    /** A stats slice is trustworthy enough to stand on its own when it has a sold-price and its
     *  price confidence is not RED (i.e. sold + active ≥ the configured red-below threshold). */
    private static boolean reliable(ConfigStatsView stats) {
        return stats.priceMedian() != null && stats.priceConfidence() != Confidence.RED;
    }

    /** Cars like the user's: same fuel/drivetrain, year ± window, km ± window. */
    private static CarOfferFilterQuery specFilter(ConsumerValuationCommand c) {
        return specFilterBuilder(c).build();
    }

    /** As {@link #specFilter} but also constrained to the PS tolerance band around the entered power. */
    private static CarOfferFilterQuery psSpecFilter(ConsumerValuationCommand c) {
        int tolerance = Math.max(PS_FLOOR, (int) Math.round(c.ps() * PS_RELATIVE));
        return specFilterBuilder(c)
                .minPs(Math.max(0, c.ps() - tolerance))
                .maxPs(c.ps() + tolerance)
                .build();
    }

    private static CarOfferFilterQuery.CarOfferFilterQueryBuilder specFilterBuilder(ConsumerValuationCommand c) {
        return CarOfferFilterQuery.builder()
                .make(c.make())
                .model(c.model())
                .generation(c.generation())
                .engine(c.fuel())
                .allWheelDrive(c.allWheelDrive())
                .minYear(c.year() - YEAR_WINDOW)
                .maxYear(c.year() + YEAR_WINDOW)
                .minKm(c.km() != null ? Math.max(0, c.km() - KM_WINDOW) : null)
                .maxKm(c.km() != null ? c.km() + KM_WINDOW : null);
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
                .ps(c.ps())
                .requestCount(existing != null ? existing.getRequestCount() + 1 : 1)
                .createdAt(existing != null ? existing.getCreatedAt() : now)
                .lastRequestedAt(now)
                .build();
    }
}
