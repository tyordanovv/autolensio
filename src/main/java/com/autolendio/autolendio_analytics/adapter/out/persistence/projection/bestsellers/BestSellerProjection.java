package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.bestsellers;

import java.math.BigDecimal;

public interface BestSellerProjection {
    String getMake();
    String getModel();
    String getComputedGeneration();
    Long getSoldCount();
    BigDecimal getPriceMedian();
}
