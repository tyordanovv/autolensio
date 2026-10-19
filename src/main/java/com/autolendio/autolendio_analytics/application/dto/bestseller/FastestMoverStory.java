package com.autolendio.autolendio_analytics.application.dto.bestseller;

import lombok.Builder;

import java.math.BigDecimal;

/**
 * The month's fastest-selling generation. Every day figure is a median, never a mean.
 * {@code nearMedianDays}/{@code aboveMedianDays} are null when either price bucket had too few
 * sold offers to state responsibly — the template omits the pricing line in that case instead of
 * asserting a data-thin split.
 */
@Builder(toBuilder = true)
public record FastestMoverStory(
        String make,
        String model,
        String generation,
        int medianDaysToSell,
        long soldCount,
        BigDecimal priceMedian,
        Integer nearMedianDays,
        Integer aboveMedianDays
) {
}
