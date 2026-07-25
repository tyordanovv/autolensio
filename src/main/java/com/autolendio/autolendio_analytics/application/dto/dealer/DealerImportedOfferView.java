package com.autolendio.autolendio_analytics.application.dto.dealer;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A dealer-imported offer, joined live to its car_offers row — make/model/price/for-sale status
 * always reflect the current car_offers state, not a snapshot taken at import time.
 */
public record DealerImportedOfferView(
        Long id,
        Long carOfferId,
        String platformId,
        String make,
        String model,
        String name,
        Integer year,
        Integer km,
        BigDecimal lastPrice,
        boolean forSale,
        LocalDate delistedAt,
        String photoUrl,
        String offerUrl,
        Integer purchasePrice,
        Instant importedAt
) {}
