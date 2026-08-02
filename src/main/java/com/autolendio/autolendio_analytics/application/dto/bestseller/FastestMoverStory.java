package com.autolendio.autolendio_analytics.application.dto.bestseller;

import lombok.Builder;

import java.math.BigDecimal;

/**
 * The month's fastest-selling generation. {@code nearMedianAvgDays}/{@code aboveMedianAvgDays}
 * are null when either price bucket had too few sold offers to average responsibly — the
 * template omits the pricing tip in that case instead of asserting a data-thin split.
 */
@Builder(toBuilder = true)
public record FastestMoverStory(
        String make,
        String model,
        String generation,
        int avgDaysToSell,
        long soldCount,
        BigDecimal priceMedian,
        Integer nearMedianAvgDays,
        Integer aboveMedianAvgDays
) {
}
