package com.autolendio.autolendio_analytics.domain.port.out.admin;

import com.autolendio.autolendio_analytics.application.dto.bestseller.BestSellerRow;

import java.util.List;

/**
 * Ranks (make, model, generation) by units sold in the trailing window, gated by a
 * minimum-sample-size confidence floor so a handful of sales never gets crowned a
 * "best seller". Window, floor, and result size are policy configured on the adapter
 * (analytics.best-sellers.*), not passed by callers.
 */
public interface BestSellerRankingQueryPort {
    List<BestSellerRow> findTopSellers();
}
