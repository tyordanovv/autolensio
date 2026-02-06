package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model;

public interface InventoryTrapProjection {
    String getMake();
    String getModel();
    String getComputedGeneration();
    Long getActive();
    Double getAvgDaysToSell();
}