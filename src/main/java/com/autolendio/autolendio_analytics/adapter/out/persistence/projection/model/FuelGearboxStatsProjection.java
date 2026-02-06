package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model;

import java.math.BigDecimal;

public interface FuelGearboxStatsProjection {
    String getFuelType();
    String getGearbox();
    Long getListingsCount();
    BigDecimal getAvgPrice();
    Double getAvgDaysOnMarket();
}