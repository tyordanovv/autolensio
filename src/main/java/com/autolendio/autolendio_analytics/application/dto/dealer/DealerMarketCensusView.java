package com.autolendio.autolendio_analytics.application.dto.dealer;

import java.util.List;

/**
 * The dealer-side census of the scraped market: how much of it carries a dealer identity,
 * how many distinct storefronts that adds up to, and how many of those are already ours.
 *
 * @param dealerCoveragePct share of all offers carrying a {@code dealer_url}; the gate on every
 *                          per-dealer feature. Low coverage is expected — private sellers never
 *                          have one, and it is only parsed on detail pages fetched since V30.
 * @param dealers           largest storefronts first; {@code registered = false} is the outbound list.
 */
public record DealerMarketCensusView(
        long totalOffers,
        long activeOffers,
        long offersWithDealer,
        long activeOffersWithDealer,
        int dealerCoveragePct,
        int activeDealerCoveragePct,
        long distinctDealers,
        long registeredDealers,
        List<DealerMarketRow> dealers
) {
    public record DealerMarketRow(
            String dealerUrl,
            String dealerName,
            String dealerLocation,
            long activeOffers,
            long soldLast90d,
            boolean registered
    ) {}
}
