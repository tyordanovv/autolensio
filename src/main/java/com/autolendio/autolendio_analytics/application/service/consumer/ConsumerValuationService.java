package com.autolendio.autolendio_analytics.application.service.consumer;

import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerPriceBand;
import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerReportData;
import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerValuationCommand;
import com.autolendio.autolendio_analytics.application.dto.model.ActiveCarRaw;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.application.dto.model.SoldCarRaw;
import com.autolendio.autolendio_analytics.application.email.ConsumerReportEmailTemplates;
import com.autolendio.autolendio_analytics.application.service.analytics.SoldCarAnalyticsCalculator;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.model.consumer.ConsumerLead;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import com.autolendio.autolendio_analytics.domain.port.in.consumer.ConsumerValuationUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.CarOfferModelAnalyticsQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.consumer.ConsumerLeadCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.consumer.ConsumerLeadQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Public-facing valuation flow: no account, no quota — the lead itself is the value
 * exchanged for the report. The report reuses the exact same stats pipeline as the
 * dealer analytics ({@link SoldCarAnalyticsCalculator} + ConfigStatsFactory), so
 * consumers and dealers always see numbers derived under identical rules. Sellers
 * and buyers get the same numbers with intent-specific framing.
 * <p>
 * The search widens over an explicit ladder — PS-banded spec, spec without PS,
 * year-widened spec (clamped to the generation's production years), whole generation —
 * and the first rung with a non-RED price confidence wins. Kilometers deliberately
 * outweigh year: the km window never widens on the way down the ladder, only the year
 * does, because within one generation mileage moves price far more than model year.
 * The displayed band itself comes from {@link ConsumerPriceBandResolver}, which guards
 * against relist-inflated "sold" prices.
 */
@Service
@Slf4j
public class ConsumerValuationService implements ConsumerValuationUseCase {

    /** One report per address per window — keeps the open endpoint from spamming inboxes. */
    private static final Duration RESEND_COOLDOWN = Duration.ofMinutes(15);
    /** Same-spec scope widens the exact year so thin configurations still yield stats. */
    private static final int YEAR_WINDOW = 1;
    /** Year window of the widened rung, clamped to the generation's production years. */
    private static final int YEAR_WIDE_WINDOW = 2;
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
    private final CarGenerationQueryPort generationQueryPort;
    private final SoldCarAnalyticsCalculator calculator;
    private final ConsumerPriceBandResolver bandResolver;
    private final ConsumerReportEmailTemplates emailTemplates;
    private final EmailNotificationPort emailPort;
    private final int highKmBucketFrom;
    private final int openTopKmFrom;

    public ConsumerValuationService(ConsumerLeadQueryPort leadQueryPort,
                                    ConsumerLeadCommandPort leadCommandPort,
                                    CarOfferModelAnalyticsQueryPort analyticsQueryPort,
                                    CarGenerationQueryPort generationQueryPort,
                                    SoldCarAnalyticsCalculator calculator,
                                    ConsumerPriceBandResolver bandResolver,
                                    ConsumerReportEmailTemplates emailTemplates,
                                    EmailNotificationPort emailPort,
                                    @Value("${analytics.consumer-valuation.high-km-bucket-from:250000}") int highKmBucketFrom,
                                    @Value("${analytics.consumer-valuation.open-top-km-from:300000}") int openTopKmFrom) {
        this.leadQueryPort = leadQueryPort;
        this.leadCommandPort = leadCommandPort;
        this.analyticsQueryPort = analyticsQueryPort;
        this.generationQueryPort = generationQueryPort;
        this.calculator = calculator;
        this.bandResolver = bandResolver;
        this.emailTemplates = emailTemplates;
        this.emailPort = emailPort;
        this.highKmBucketFrom = highKmBucketFrom;
        this.openTopKmFrom = openTopKmFrom;
    }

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

        ConsumerReportData data = buildReportData(command);

        EmailMessage report = intent == ConsumerLead.Intent.SELL
                ? emailTemplates.sellValuationReport(command, data)
                : emailTemplates.buyValuationReport(command, data);
        emailPort.send(report);
        log.info("{} valuation report queued for {} ({} {} {}, scope {})",
                intent, command.email(), command.make(), command.model(), command.generation(), data.scope());
    }

    // ── slice ladder ─────────────────────────────────────────────────

    /** One evaluated filter scope: the query, its raw rows, and the factory-built stats. */
    private record Slice(CarOfferFilterQuery filter,
                         List<SoldCarRaw> sold,
                         List<ActiveCarRaw> active,
                         ConfigStatsView stats) {}

    private record Rung(ConsumerReportData.Scope scope, CarOfferFilterQuery filter) {}

    private ConsumerReportData buildReportData(ConsumerValuationCommand command) {
        Slice generation = slice(modelFilter(command));

        for (Rung rung : ladder(command)) {
            Slice slice = slice(rung.filter());
            if (accepted(slice)) {
                return reportData(slice, generation, rung.scope());
            }
        }
        return reportData(generation, generation, ConsumerReportData.Scope.GENERATION);
    }

    private List<Rung> ladder(ConsumerValuationCommand command) {
        List<Rung> rungs = new ArrayList<>();
        if (command.ps() != null) {
            rungs.add(new Rung(ConsumerReportData.Scope.SPEC, psSpecFilter(command)));
        }
        rungs.add(new Rung(
                command.ps() != null ? ConsumerReportData.Scope.PS_RELAXED : ConsumerReportData.Scope.SPEC,
                specFilter(command)));
        CarOfferFilterQuery yearWidened = yearWidenedFilter(command);
        // generation bounds can clamp the widened window back onto the spec window — skip the duplicate
        if (!yearWidened.equals(specFilter(command))) {
            rungs.add(new Rung(ConsumerReportData.Scope.YEAR_WIDENED, yearWidened));
        }
        return rungs;
    }

    private Slice slice(CarOfferFilterQuery filter) {
        List<SoldCarRaw> sold = analyticsQueryPort.findSoldOffers(filter);
        List<ActiveCarRaw> active = analyticsQueryPort.findActiveOffers(filter);
        return new Slice(filter, sold, active, calculator.overallStats(sold, active));
    }

    /**
     * A rung is accepted once its price confidence clears RED (sold + active at or above
     * the configured threshold) — it can then support either a sold band or a
     * listing-anchored one. A sold price median alone is deliberately not required.
     */
    private static boolean accepted(Slice slice) {
        return slice.stats().priceConfidence() != Confidence.RED;
    }

    private ConsumerReportData reportData(Slice slice, Slice generation, ConsumerReportData.Scope scope) {
        ConsumerPriceBand band = accepted(slice)
                ? bandResolver.resolve(
                        slice.stats(),
                        slice.sold().stream().map(SoldCarRaw::lastPrice).toList(),
                        slice.active().stream().map(ActiveCarRaw::lastPrice).toList(),
                        generation.stats())
                : null;
        return new ConsumerReportData(slice.stats(), generation.stats(), band, scope, slice.filter());
    }

    // ── filters ──────────────────────────────────────────────────────

    /** Cars like the user's: same fuel/drivetrain, year ± window, km bucket. */
    private CarOfferFilterQuery specFilter(ConsumerValuationCommand c) {
        return specFilterBuilder(c).build();
    }

    /** As {@link #specFilter} but also constrained to the PS tolerance band around the entered power. */
    private CarOfferFilterQuery psSpecFilter(ConsumerValuationCommand c) {
        int tolerance = Math.max(PS_FLOOR, (int) Math.round(c.ps() * PS_RELATIVE));
        return specFilterBuilder(c)
                .minPs(Math.max(0, c.ps() - tolerance))
                .maxPs(c.ps() + tolerance)
                .build();
    }

    /**
     * Year ± {@link #YEAR_WIDE_WINDOW}, clamped to the generation's production years —
     * widening must never import a different generation's cars. Km window unchanged.
     */
    private CarOfferFilterQuery yearWidenedFilter(ConsumerValuationCommand c) {
        int minYear = c.year() - YEAR_WIDE_WINDOW;
        int maxYear = c.year() + YEAR_WIDE_WINDOW;
        Optional<CarGeneration> generation =
                generationQueryPort.findGeneration(c.make(), c.model(), c.generation());
        if (generation.isPresent()) {
            Integer start = generation.get().startYear();
            Integer end = generation.get().endYear();
            if (start != null) {
                minYear = Math.max(minYear, start);
            }
            if (end != null) {
                maxYear = Math.min(maxYear, end);
            }
        } else {
            log.debug("No generation row for {} {} {} — widening years unclamped",
                    c.make(), c.model(), c.generation());
        }
        // a mistyped year outside the recorded bounds must still cover itself
        minYear = Math.min(minYear, c.year());
        maxYear = Math.max(maxYear, c.year());
        return specFilterBuilder(c).minYear(minYear).maxYear(maxYear).build();
    }

    private CarOfferFilterQuery.CarOfferFilterQueryBuilder specFilterBuilder(ConsumerValuationCommand c) {
        KmBounds km = kmBounds(c.km());
        return CarOfferFilterQuery.builder()
                .make(c.make())
                .model(c.model())
                .generation(c.generation())
                .engine(c.fuel())
                .allWheelDrive(c.allWheelDrive())
                .minYear(c.year() - YEAR_WINDOW)
                .maxYear(c.year() + YEAR_WINDOW)
                .minKm(km.min())
                .maxKm(km.max());
    }

    private record KmBounds(Integer min, Integer max) {}

    /**
     * Normal mileage keeps the symmetric ±{@link #KM_WINDOW} window. High mileage switches
     * to buckets: a symmetric window around e.g. 320,000 km would import much-fresher cars'
     * prices from below while cutting off the sparse tail above, so 250–300k km cars compare
     * within that bracket and 300k+ cars compare open-ended.
     */
    private KmBounds kmBounds(Integer km) {
        if (km == null) {
            return new KmBounds(null, null);
        }
        if (km >= openTopKmFrom) {
            return new KmBounds(openTopKmFrom, null);
        }
        if (km >= highKmBucketFrom) {
            return new KmBounds(highKmBucketFrom, openTopKmFrom);
        }
        return new KmBounds(Math.max(0, km - KM_WINDOW), km + KM_WINDOW);
    }

    /** Whole-generation market context, and the last rung of the ladder. */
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
