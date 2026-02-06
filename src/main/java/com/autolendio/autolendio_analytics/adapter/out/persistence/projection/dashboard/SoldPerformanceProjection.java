package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard;

public interface SoldPerformanceProjection {
    String getMake();
    String getModel();
    String getComputedGeneration();
    Long getSoldUnits();
    Integer getAvgDaysToSell();
}