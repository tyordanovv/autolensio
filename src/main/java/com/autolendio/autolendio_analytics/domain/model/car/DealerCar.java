package com.autolendio.autolendio_analytics.domain.model.car;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;

@Value
@Builder(toBuilder = true)
public class DealerCar {

    Long id;
    String userId;
    String make;
    String model;
    String generation;
    Integer year;
    Integer km;
    Integer ps;
    String fuelType;
    String gearbox;
    String engineSize;
    String color;
    Boolean awd;
    Integer price;
    Integer purchasePrice;
    DealerCarStatus status;
    Instant publishedAt;
    Instant soldAt;
    Instant createdAt;
    Instant updatedAt;

    public static DealerCar create(
            String userId,
            String make,
            String model,
            String generation,
            Integer year,
            Integer km,
            Integer ps,
            String fuelType,
            String gearbox,
            String engineSize,
            String color,
            Boolean awd,
            Integer price,
            Integer purchasePrice,
            Instant publishedAt,
            Instant soldAt
    ) {
        validate(make, model, year, km, ps, price, purchasePrice);

        Instant now = Instant.now();

        return DealerCar.builder()
                .userId(userId)
                .make(make.trim())
                .model(model.trim())
                .generation(generation)
                .year(year)
                .km(km)
                .ps(ps)
                .fuelType(fuelType)
                .gearbox(gearbox)
                .engineSize(engineSize)
                .color(color)
                .awd(awd != null ? awd : false)
                .price(price)
                .purchasePrice(purchasePrice)
                .status(DealerCarStatus.WAITING)
                .publishedAt(publishedAt)
                .soldAt(soldAt)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    public DealerCar update(
            String make,
            String model,
            String generation,
            Integer year,
            Integer km,
            Integer ps,
            String fuelType,
            String gearbox,
            String engineSize,
            String color,
            Boolean awd,
            Integer price,
            Integer purchasePrice,
            DealerCarStatus status,
            Instant publishedAt,
            Instant soldAt
    ) {
        validate(make, model, year, km, ps, price, purchasePrice);

        return this.toBuilder()
                .make(make.trim())
                .model(model.trim())
                .generation(generation)
                .year(year)
                .km(km)
                .ps(ps)
                .fuelType(fuelType)
                .gearbox(gearbox)
                .engineSize(engineSize)
                .color(color)
                .awd(awd != null ? awd : false)
                .price(price)
                .purchasePrice(purchasePrice)
                .status(status)
                .publishedAt(publishedAt)
                .soldAt(soldAt)
                .updatedAt(Instant.now())
                .build();
    }

    private static void validate(String make, String model, Integer year, Integer km, Integer ps, Integer price, Integer purchasePrice) {
        if (make == null || make.isBlank()) {
            throw new IllegalArgumentException("Make cannot be blank");
        }
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("Model cannot be blank");
        }
        if (year == null || year < 1900 || year > 2100) {
            throw new IllegalArgumentException("Year must be between 1900 and 2100");
        }
        if (km == null || km < 0) {
            throw new IllegalArgumentException("Km cannot be negative");
        }
        if (ps == null || ps < 0) {
            throw new IllegalArgumentException("PS cannot be negative");
        }
        if (price == null || price < 0) {
            throw new IllegalArgumentException("Price cannot be negative");
        }
        if (purchasePrice != null && purchasePrice < 0) {
            throw new IllegalArgumentException("Purchase price cannot be negative");
        }
    }
}
