package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportedOfferView;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Builder
public record DealerImportedOfferResponse(
        Long id,
        Long carOfferId,
        String make,
        String model,
        String name,
        Integer year,
        Integer km,
        BigDecimal price,
        String status,
        LocalDate delistedAt,
        String photoUrl,
        String offerUrl,
        Integer purchasePrice,
        Instant importedAt
) {
    public static DealerImportedOfferResponse from(DealerImportedOfferView view) {
        return DealerImportedOfferResponse.builder()
                .id(view.id())
                .carOfferId(view.carOfferId())
                .make(view.make())
                .model(view.model())
                .name(view.name())
                .year(view.year())
                .km(view.km())
                .price(view.lastPrice())
                .status(view.forSale() ? "FOR_SALE" : "DELISTED")
                .delistedAt(view.delistedAt())
                .photoUrl(view.photoUrl())
                .offerUrl(view.offerUrl())
                .purchasePrice(view.purchasePrice())
                .importedAt(view.importedAt())
                .build();
    }
}
