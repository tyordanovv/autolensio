package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface SoldCarRawProjection {
    String getEngine();
    String getGearbox();
    Integer getKm();
    BigDecimal getLastPrice();
    LocalDate getListingCreatedAt();
    LocalDate getSoldDate();
}
