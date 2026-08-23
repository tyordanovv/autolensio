package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model;

import java.math.BigDecimal;

public interface ActiveCarRawProjection {
    String getEngine();
    String getGearbox();
    Integer getKm();
    BigDecimal getLastPrice();
    Integer getDaysListed();
}
