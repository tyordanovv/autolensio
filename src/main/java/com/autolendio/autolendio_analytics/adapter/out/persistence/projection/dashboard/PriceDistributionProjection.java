package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard;

import java.math.BigDecimal;

public interface PriceDistributionProjection {
    String getMake();
    String getModel();
    String getComputedGeneration();
    BigDecimal getP25();
    BigDecimal getMedian();
    BigDecimal getP75();
}