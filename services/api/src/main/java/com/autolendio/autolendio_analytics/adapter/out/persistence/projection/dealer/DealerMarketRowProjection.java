package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dealer;

public interface DealerMarketRowProjection {
    String getDealerUrl();
    String getDealerName();
    String getDealerLocation();
    Long getActiveOffers();
    Long getSoldLast90d();
    Boolean getRegistered();
}
