package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.bestsellers;

public interface LongStayerProjection {
    String getMake();
    String getModel();
    String getComputedGeneration();
    Long getStaleCount();
    Integer getMaxDaysListed();
    Integer getPriceGapPct();
}
