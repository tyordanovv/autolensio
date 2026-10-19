package com.autolendio.autolendio_analytics.application.dto.bestseller;

import lombok.Builder;

/**
 * The month's generation with the largest share of its live listings stuck past the stale-days
 * threshold. {@code priceGapPct} is null when the generation's active price median can't be
 * computed — the template omits the price line in that case.
 *
 * <p>There is deliberately no "oldest listing" figure here: the campaign used to print the age
 * of the single oldest car next to the stale count, which read as "N cars have all sat for X
 * days" — a claim only one car satisfied.
 */
@Builder(toBuilder = true)
public record LongStayerStory(
        String make,
        String model,
        String generation,
        long staleCount,
        long activeCount,
        Integer priceGapPct
) {

    /** Stale listings as a rounded percentage of all live listings of the generation. */
    public int stalePct() {
        return activeCount == 0 ? 0 : (int) Math.round(100.0 * staleCount / activeCount);
    }
}
