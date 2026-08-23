package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportedOfferView;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Builder
public record DealerImportedOfferResponse(
        Long id,
        Long carOfferId,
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
        BigDecimal price,
        String status,
        LocalDate listedAt,
        LocalDate delistedAt,
        Integer daysListed,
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
                .generation(view.generation())
                .year(view.year())
                .km(view.km())
                .ps(view.ps())
                .fuel(view.fuel())
                .gearbox(view.gearbox())
                .allWheelDrive(view.allWheelDrive())
                .price(view.lastPrice())
                .status(view.forSale() ? "FOR_SALE" : "DELISTED")
                .listedAt(view.listedAt())
                .delistedAt(view.delistedAt())
                .daysListed(daysListed(view))
                .photoUrl(view.photoUrl())
                .offerUrl(view.offerUrl())
                .purchasePrice(view.purchasePrice())
                .importedAt(view.importedAt())
                .build();
    }

    /**
     * How long this listing has been (or was) on the market. Unlike {@code DealerCarResponse}'s
     * {@code daysOnMarket}, this one is also populated while the car is still for sale — that
     * "days so far" number is exactly what the aging signal on the garage card compares against
     * the market's median days-to-sell.
     */
    private static Integer daysListed(DealerImportedOfferView view) {
        if (view.listedAt() == null) {
            return null;
        }
        LocalDate end = view.forSale() ? LocalDate.now() : view.delistedAt();
        if (end == null || end.isBefore(view.listedAt())) {
            return null;
        }
        return (int) ChronoUnit.DAYS.between(view.listedAt(), end);
    }
}
