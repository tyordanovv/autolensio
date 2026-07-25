package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dealer;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public interface ImportedOfferProjection {
    Long getId();
    Long getCarOfferId();
    String getPlatformId();
    String getMake();
    String getModel();
    String getName();
    Integer getYear();
    Integer getKm();
    BigDecimal getLastPrice();
    Boolean getForSale();
    LocalDate getDelistedAt();
    String getPhotoUrl();
    String getOfferUrl();
    Integer getPurchasePrice();
    Instant getImportedAt();
}
