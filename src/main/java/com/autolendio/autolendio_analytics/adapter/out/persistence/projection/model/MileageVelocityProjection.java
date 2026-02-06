package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model;

public interface MileageVelocityProjection {
    String getMileageRange();
    Long getSoldUnits();
    Double getAvgDaysToSell();
}