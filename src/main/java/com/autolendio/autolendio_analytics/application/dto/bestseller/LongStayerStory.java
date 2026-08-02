package com.autolendio.autolendio_analytics.application.dto.bestseller;

import lombok.Builder;

/**
 * The month's generation with the most active listings stuck past the stale-days threshold.
 * {@code priceGapPct} is null when the generation's active price median can't be computed (no
 * other active listings to compare against) — the template omits the pricing tip in that case.
 */
@Builder(toBuilder = true)
public record LongStayerStory(
        String make,
        String model,
        String generation,
        long staleCount,
        int maxDaysListed,
        Integer priceGapPct
) {
}
