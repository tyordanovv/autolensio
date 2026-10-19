package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.bestsellers;

import java.math.BigDecimal;

public interface FastestMoverProjection {
    String getMake();
    String getModel();
    String getComputedGeneration();
    Long getSoldCount();
    Integer getMedianDaysToSell();
    BigDecimal getPriceMedian();
    Integer getNearMedianDays();
    Integer getAboveMedianDays();
}
