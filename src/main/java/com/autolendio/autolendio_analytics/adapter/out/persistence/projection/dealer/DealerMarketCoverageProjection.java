package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dealer;

public interface DealerMarketCoverageProjection {
    Long getTotalOffers();
    Long getActiveOffers();
    Long getOffersWithDealer();
    Long getActiveOffersWithDealer();
    Long getDistinctDealers();
    Long getRegisteredDealers();
}
