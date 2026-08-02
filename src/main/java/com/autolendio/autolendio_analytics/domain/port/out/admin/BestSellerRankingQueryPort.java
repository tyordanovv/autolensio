package com.autolendio.autolendio_analytics.domain.port.out.admin;

import com.autolendio.autolendio_analytics.application.dto.bestseller.FastestMoverStory;
import com.autolendio.autolendio_analytics.application.dto.bestseller.LongStayerStory;

import java.util.Optional;

/**
 * Backs the two independent stories of the monthly campaign email. Each is gated by its own
 * minimum-sample-size confidence floor so a handful of sales/listings never gets called out by
 * name in a marketing email — empty when no generation qualifies this month. Window, floors, and
 * thresholds are policy configured on the adapter (analytics.market-movers.*), not passed by
 * callers.
 */
public interface BestSellerRankingQueryPort {
    Optional<FastestMoverStory> findFastestMover();

    Optional<LongStayerStory> findLongestStayer();
}
