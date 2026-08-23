package com.autolendio.autolendio_analytics.application.dto.dealer;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A dealer-imported offer, joined live to its car_offers row — spec, price and for-sale
 * status always reflect the current car_offers state, not a snapshot taken at import time.
 *
 * <p>The spec fields (generation/ps/fuel/gearbox/awd) are carried even though the card only
 * shows some of them: they are what {@code GarageBenchmarkService} needs to find this car's
 * comparable slice, and re-reading car_offers a second time to get them would be a join for
 * data this query already has in hand.
 */
public record DealerImportedOfferView(
        Long id,
        Long carOfferId,
        String platformId,
        String make,
        String model,
        String name,
        String generation,
        Integer year,
        Integer km,
        Integer ps,
        String fuel,
        String gearbox,
        Boolean allWheelDrive,
        BigDecimal lastPrice,
        boolean forSale,
        LocalDate listedAt,
        LocalDate delistedAt,
        String photoUrl,
        String offerUrl,
        Integer purchasePrice,
        Instant importedAt
) {}
