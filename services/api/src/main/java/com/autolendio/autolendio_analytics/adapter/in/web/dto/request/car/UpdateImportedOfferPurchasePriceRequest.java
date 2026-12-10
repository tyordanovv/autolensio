package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.car;

import jakarta.validation.constraints.Min;

/** {@code purchasePrice} is optional — {@code null} clears the dealer's acquisition-cost note. */
public record UpdateImportedOfferPurchasePriceRequest(@Min(0) Integer purchasePrice) {}
