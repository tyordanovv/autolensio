package com.autolendio.autolendio_analytics.application.service.analytics;

import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Single place where confidence policy and the RED⇒null gating are applied.
 * Every {@link ConfigStatsView} in the system must be built through this factory so all
 * surfaces publish identical numbers under identical rules.
 * <p>
 * Thresholds are business policy, configurable via properties:
 * velocity — RED if soldCount &lt; velocity-red-below, GREEN if &gt; velocity-green-above;
 * price — same bounds applied to (soldCount + activeCount).
 */
@Component
public class ConfigStatsFactory {

    private final int velocityRedBelow;
    private final int velocityGreenAbove;
    private final int priceRedBelow;
    private final int priceGreenAbove;
    private final int minActiveForLiveAge;
    private final int staleAfterDays;

    public ConfigStatsFactory(
            @Value("${analytics.confidence.velocity-red-below:5}") int velocityRedBelow,
            @Value("${analytics.confidence.velocity-green-above:15}") int velocityGreenAbove,
            @Value("${analytics.confidence.price-red-below:5}") int priceRedBelow,
            @Value("${analytics.confidence.price-green-above:15}") int priceGreenAbove,
            @Value("${analytics.aging.min-sample-size:12}") int minActiveForLiveAge,
            @Value("${analytics.aging.stale-after-days:90}") int staleAfterDays) {
        this.velocityRedBelow = velocityRedBelow;
        this.velocityGreenAbove = velocityGreenAbove;
        this.priceRedBelow = priceRedBelow;
        this.priceGreenAbove = priceGreenAbove;
        this.minActiveForLiveAge = minActiveForLiveAge;
        this.staleAfterDays = staleAfterDays;
    }

    /** The window {@code staleSharePct} counts against, so callers can label the number. */
    public int staleAfterDays() {
        return staleAfterDays;
    }

    public ConfigStatsView build(long soldCount,
                                 long activeCount,
                                 Integer dtsMedian,
                                 Integer dtsP25,
                                 Integer dtsP75,
                                 BigDecimal priceP25,
                                 BigDecimal priceMedian,
                                 BigDecimal priceP75,
                                 BigDecimal askingMedian,
                                 Integer staleSharePct) {
        Confidence dtsConfidence = velocityConfidence(soldCount);
        Confidence priceConfidence = priceConfidence(soldCount, activeCount);
        boolean publishDts = dtsConfidence != Confidence.RED;
        // Stale-share gating is its own rule, not the velocity or price confidence: those are
        // driven by soldCount, and how long current listings have sat is measured purely on
        // the active side. A slice with no sales at all can still have a trustworthy one.
        boolean publishLiveAge = activeCount >= minActiveForLiveAge;

        return new ConfigStatsView(
                soldCount,
                activeCount,
                publishDts ? dtsMedian : null,
                publishDts ? dtsP25 : null,
                publishDts ? dtsP75 : null,
                dtsConfidence,
                priceP25,
                priceMedian,
                priceP75,
                askingMedian,
                askingGapPct(askingMedian, priceMedian, priceConfidence),
                priceConfidence,
                publishLiveAge ? staleSharePct : null,
                staleAfterDays
        );
    }

    /** Confidence for days-to-sell stats — based on sold count only. */
    public Confidence velocityConfidence(long soldCount) {
        if (soldCount < velocityRedBelow) return Confidence.RED;
        if (soldCount > velocityGreenAbove) return Confidence.GREEN;
        return Confidence.AMBER;
    }

    /** Confidence for price stats — actives contribute price signal, so both count. */
    public Confidence priceConfidence(long soldCount, long activeCount) {
        long total = soldCount + activeCount;
        if (total < priceRedBelow) return Confidence.RED;
        if (total > priceGreenAbove) return Confidence.GREEN;
        return Confidence.AMBER;
    }

    private static Integer askingGapPct(BigDecimal askingMedian, BigDecimal priceMedian, Confidence priceConfidence) {
        if (askingMedian == null || priceMedian == null || priceConfidence == Confidence.RED
                || priceMedian.signum() == 0) {
            return null;
        }
        return askingMedian.subtract(priceMedian)
                .multiply(BigDecimal.valueOf(100))
                .divide(priceMedian, 0, RoundingMode.HALF_UP)
                .intValue();
    }
}
