package com.autolendio.autolendio_analytics.application.comparables;

import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.CarOfferModelAnalyticsQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.CarStatsCalculationPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationQueryPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Finds the tightest slice of the market that still says something statistically usable
 * about one specific car. Shared by the public consumer report and the dealer garage
 * benchmark so the two can never quote different comparables for the same car.
 *
 * <p>The search widens over an explicit ladder — PS-banded spec, spec without PS,
 * year-widened spec (clamped to the generation's production years), whole generation —
 * and the first rung with a non-RED price confidence wins. Kilometers deliberately
 * outweigh year: the km window never widens on the way down the ladder, only the year
 * does, because within one generation mileage moves price far more than model year.
 *
 * <p>Every rung goes through {@link CarStatsCalculationPort} (and therefore
 * {@code ConfigStatsFactory}), so confidence policy and the RED-to-null gating are applied
 * identically here and on the analytics detail page.
 *
 * <p>Cost: one sold + one active query per <em>evaluated</em> rung, and rungs are evaluated
 * lazily, so a well-covered spec never runs the wider queries. Both queries are cached by
 * {@link CarOfferFilterQuery#cacheKey()}, so a garage full of cars of the same model
 * resolves against a handful of distinct queries rather than one pair per car.
 */
@Component
@Slf4j
public class ComparableSliceResolver {

    /** Same-spec scope widens the exact year so thin configurations still yield stats. */
    private static final int YEAR_WINDOW = 1;
    /** Year window of the widened rung, clamped to the generation's production years. */
    private static final int YEAR_WIDE_WINDOW = 2;
    private static final int KM_WINDOW = 25_000;
    /**
     * Power tolerance around the car's PS. Scraped {@code car_offers.ps} is rounded noise
     * (a true 255 is often logged 250/260), so we match a band, not an exact value. Relative
     * with an absolute floor: 10% but never tighter than 15 PS — wide enough to absorb
     * rounding at low power, still narrow enough to keep 600 PS variants apart from 150 PS ones.
     */
    private static final int PS_FLOOR = 15;
    private static final double PS_RELATIVE = 0.10;

    private final CarOfferModelAnalyticsQueryPort analyticsQueryPort;
    private final CarGenerationQueryPort generationQueryPort;
    private final CarStatsCalculationPort calculator;
    private final int highKmBucketFrom;
    private final int openTopKmFrom;

    public ComparableSliceResolver(
            CarOfferModelAnalyticsQueryPort analyticsQueryPort,
            CarGenerationQueryPort generationQueryPort,
            CarStatsCalculationPort calculator,
            @Value("${analytics.consumer-valuation.high-km-bucket-from:250000}") int highKmBucketFrom,
            @Value("${analytics.consumer-valuation.open-top-km-from:300000}") int openTopKmFrom) {
        this.analyticsQueryPort = analyticsQueryPort;
        this.generationQueryPort = generationQueryPort;
        this.calculator = calculator;
        this.highKmBucketFrom = highKmBucketFrom;
        this.openTopKmFrom = openTopKmFrom;
    }

    /**
     * The accepted rung plus the whole-generation slice.
     *
     * @param accepted   tightest rung with a price signal, or the generation slice when none had one
     * @param generation whole-generation context; also calibrates the negotiation discount
     *                   in {@link MarketPriceBandResolver}
     */
    public record Resolution(ComparableSlice accepted, ComparableSlice generation) {}

    /**
     * Rungs are walked in order and evaluated only until one has a price signal, so a
     * well-covered spec never pays for the wider queries below it. The generation slice is
     * always resolved — it is both the last rung and the market context every caller shows
     * alongside the accepted slice.
     */
    public Resolution resolve(ComparableSpec spec) {
        ComparableSlice generation = slice(ComparableScope.GENERATION, generationFilter(spec));
        CarOfferFilterQuery specFilter = specFilter(spec);

        if (spec.ps() != null) {
            ComparableSlice psBanded = slice(ComparableScope.SPEC, psSpecFilter(spec));
            if (psBanded.hasPriceSignal()) {
                return new Resolution(psBanded, generation);
            }
        }

        ComparableSlice specSlice = slice(
                spec.ps() != null ? ComparableScope.PS_RELAXED : ComparableScope.SPEC, specFilter);
        if (specSlice.hasPriceSignal()) {
            return new Resolution(specSlice, generation);
        }

        CarOfferFilterQuery yearWidened = yearWidenedFilter(spec);
        // generation bounds can clamp the widened window back onto the spec window — skip the duplicate
        if (!yearWidened.equals(specFilter)) {
            ComparableSlice widened = slice(ComparableScope.YEAR_WIDENED, yearWidened);
            if (widened.hasPriceSignal()) {
                return new Resolution(widened, generation);
            }
        }

        return new Resolution(generation, generation);
    }

    private ComparableSlice slice(ComparableScope scope, CarOfferFilterQuery filter) {
        var sold = analyticsQueryPort.findSoldOffers(filter);
        var active = analyticsQueryPort.findActiveOffers(filter);
        return new ComparableSlice(scope, filter, sold, active, calculator.overallStats(sold, active));
    }

    // ── filters ──────────────────────────────────────────────────────

    /** Cars like this one: same fuel/drivetrain, year within the window, km bucket. */
    private CarOfferFilterQuery specFilter(ComparableSpec spec) {
        return specFilterBuilder(spec).build();
    }

    /** As {@link #specFilter} but also constrained to the PS tolerance band around the car's power. */
    private CarOfferFilterQuery psSpecFilter(ComparableSpec spec) {
        int tolerance = Math.max(PS_FLOOR, (int) Math.round(spec.ps() * PS_RELATIVE));
        return specFilterBuilder(spec)
                .minPs(Math.max(0, spec.ps() - tolerance))
                .maxPs(spec.ps() + tolerance)
                .build();
    }

    /**
     * Year plus/minus {@link #YEAR_WIDE_WINDOW}, clamped to the generation's production years —
     * widening must never import a different generation's cars. Km window unchanged.
     */
    private CarOfferFilterQuery yearWidenedFilter(ComparableSpec spec) {
        int minYear = spec.year() - YEAR_WIDE_WINDOW;
        int maxYear = spec.year() + YEAR_WIDE_WINDOW;
        Optional<CarGeneration> generation =
                generationQueryPort.findGeneration(spec.make(), spec.model(), spec.generation());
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
                    spec.make(), spec.model(), spec.generation());
        }
        // a year outside the recorded bounds must still cover itself
        minYear = Math.min(minYear, spec.year());
        maxYear = Math.max(maxYear, spec.year());
        return specFilterBuilder(spec).minYear(minYear).maxYear(maxYear).build();
    }

    private CarOfferFilterQuery.CarOfferFilterQueryBuilder specFilterBuilder(ComparableSpec spec) {
        KmBounds km = kmBounds(spec.km());
        return CarOfferFilterQuery.builder()
                .make(spec.make())
                .model(spec.model())
                .generation(spec.generation())
                .engine(spec.fuel())
                .allWheelDrive(spec.allWheelDrive())
                .minYear(spec.year() - YEAR_WINDOW)
                .maxYear(spec.year() + YEAR_WINDOW)
                .minKm(km.min())
                .maxKm(km.max());
    }

    /** Whole-generation market context, and the last rung of the ladder. */
    private static CarOfferFilterQuery generationFilter(ComparableSpec spec) {
        return CarOfferFilterQuery.builder()
                .make(spec.make())
                .model(spec.model())
                .generation(spec.generation())
                .build();
    }

    private record KmBounds(Integer min, Integer max) {}

    /**
     * Normal mileage keeps the symmetric {@link #KM_WINDOW} window. High mileage switches
     * to buckets: a symmetric window around e.g. 320,000 km would import much-fresher cars'
     * prices from below while cutting off the sparse tail above, so 250-300k km cars compare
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
}
