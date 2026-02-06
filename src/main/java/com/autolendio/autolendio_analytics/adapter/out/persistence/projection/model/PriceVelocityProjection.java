package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model;

public interface PriceVelocityProjection {
    String getPriceBucket();
    Long getSoldUnits();
    Double getAvgDaysToSell();
}