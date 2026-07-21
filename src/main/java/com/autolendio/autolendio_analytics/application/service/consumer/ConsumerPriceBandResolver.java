package com.autolendio.autolendio_analytics.application.service.consumer;

import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerPriceBand;
import com.autolendio.autolendio_analytics.application.service.analytics.SoldCarAnalyticsCalculator;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Consumer-report policy for turning one slice's raw prices into the displayed band.
 * <p>
 * "Sold" here means delisted-at-asking-price, which relist churn can inflate: a car
 * bumped at 25k over and over produces several fake 25k "sales" while comparable cars
 * are listed at 20k. This resolver defends against that by trusting sold prices only
 * when the sample is big enough AND not priced above the same slice's asking median
 * (cars do not sell above ask). Otherwise the band anchors on active asking prices
 * reduced by the typical negotiation discount — numbers the reader can verify against
 * live listings.
 */
@Component
public class ConsumerPriceBandResolver {

    /** Below this many asking prices the asking median is too noisy to veto a sold band. */
    private static final int MIN_ASKING_FOR_SANITY_CHECK = 3;
    private static final double MIN_DISCOUNT_PCT = 3.0;
    private static final double MAX_DISCOUNT_PCT = 15.0;

    private final int minSoldForSoldBand;
    private final double defaultDiscountPct;

    public ConsumerPriceBandResolver(
            @Value("${analytics.consumer-valuation.min-sold-for-sold-band:8}") int minSoldForSoldBand,
            @Value("${analytics.consumer-valuation.negotiation-discount-pct:8}") double defaultDiscountPct) {
        this.minSoldForSoldBand = minSoldForSoldBand;
        this.defaultDiscountPct = defaultDiscountPct;
    }

    /**
     * @param sliceStats    factory-built stats of the accepted slice (counts, medians)
     * @param soldPrices    the slice's raw sold prices
     * @param askingPrices  the slice's raw active asking prices
     * @param modelStats    whole-generation stats — its askingGapPct calibrates the
     *                      negotiation discount when available
     * @return the band to display, or null when the slice has no price signal at all
     */
    public ConsumerPriceBand resolve(ConfigStatsView sliceStats,
                                     List<BigDecimal> soldPrices,
                                     List<BigDecimal> askingPrices,
                                     ConfigStatsView modelStats) {
        List<BigDecimal> sold = nonNullSorted(soldPrices);
        List<BigDecimal> asking = nonNullSorted(askingPrices);

        boolean soldContradictsAsking = sliceStats.priceMedian() != null
                && sliceStats.askingMedian() != null
                && asking.size() >= MIN_ASKING_FOR_SANITY_CHECK
                && sliceStats.priceMedian().compareTo(sliceStats.askingMedian()) > 0;

        if (sold.size() >= minSoldForSoldBand && !soldContradictsAsking) {
            return band(sold, ConsumerPriceBand.Source.SOLD);
        }
        if (!asking.isEmpty()) {
            BigDecimal factor = discountFactor(modelStats);
            List<BigDecimal> pool = new ArrayList<>(asking.stream()
                    .map(price -> price.multiply(factor))
                    .toList());
            // contaminated sold prices must not drag the anchored band back up
            if (!soldContradictsAsking) {
                pool.addAll(sold);
            }
            return band(pool.stream().sorted().toList(), ConsumerPriceBand.Source.LISTING_ANCHORED);
        }
        if (!sold.isEmpty()) {
            return band(sold, ConsumerPriceBand.Source.SOLD_THIN);
        }
        return null;
    }

    private static ConsumerPriceBand band(List<BigDecimal> sortedPrices, ConsumerPriceBand.Source source) {
        return new ConsumerPriceBand(
                SoldCarAnalyticsCalculator.percentilePrice(sortedPrices, 0.25),
                SoldCarAnalyticsCalculator.percentilePrice(sortedPrices, 0.5),
                SoldCarAnalyticsCalculator.percentilePrice(sortedPrices, 0.75),
                source);
    }

    /**
     * Asking → expected-sale conversion. The generation's observed asking-over-sold gap
     * g translates to a discount of g/(100+g); clamped so one odd generation can neither
     * erase the discount nor turn it into a fire sale. Falls back to the configured
     * default when the generation has no publishable gap.
     */
    private BigDecimal discountFactor(ConfigStatsView modelStats) {
        double discountPct = defaultDiscountPct;
        Integer gap = modelStats != null ? modelStats.askingGapPct() : null;
        if (gap != null && gap > 0) {
            discountPct = Math.clamp(100.0 * gap / (100.0 + gap), MIN_DISCOUNT_PCT, MAX_DISCOUNT_PCT);
        }
        return BigDecimal.valueOf(1 - discountPct / 100.0).setScale(4, RoundingMode.HALF_UP);
    }

    private static List<BigDecimal> nonNullSorted(List<BigDecimal> prices) {
        return prices.stream().filter(java.util.Objects::nonNull).sorted().toList();
    }
}
