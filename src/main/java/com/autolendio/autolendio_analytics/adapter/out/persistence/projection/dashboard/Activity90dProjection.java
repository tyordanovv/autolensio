package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard;

public interface Activity90dProjection {
    String getMake();
    String getModel();
    String getComputedGeneration();
    Long getActive();
    Long getSoldLast90d();
}