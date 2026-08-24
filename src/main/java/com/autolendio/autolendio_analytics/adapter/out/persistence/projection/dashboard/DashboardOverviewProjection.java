package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard;

import java.math.BigDecimal;

public interface DashboardOverviewProjection {
    String getMake();
    String getModel();
    String getComputedGeneration();
    Long getActiveCount();
    Long getSoldCount();
    Double getDtsMedian();
    Double getDtsP25();
    Double getDtsP75();
    BigDecimal getPriceP25();
    BigDecimal getPriceMedian();
    BigDecimal getPriceP75();
    BigDecimal getAskingMedian();
    Double getLiveDaysListedMedian();
    Double getLiveDaysListedP75();
}
