package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car;

import com.autolendio.autolendio_analytics.domain.model.car.DealerCar;
import lombok.Builder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Builder
public record DealerCarResponse(
        Long id,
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
        String status,
        Instant publishedAt,
        Instant soldAt,
        Long daysOnMarket,
        Instant createdAt,
        Instant updatedAt
) {
    public static DealerCarResponse from(DealerCar car) {
        Long days = (car.getPublishedAt() != null && car.getSoldAt() != null)
                ? ChronoUnit.DAYS.between(car.getPublishedAt(), car.getSoldAt())
                : null;

        return DealerCarResponse.builder()
                .id(car.getId())
                .userId(car.getUserId())
                .make(car.getMake())
                .model(car.getModel())
                .generation(car.getGeneration())
                .year(car.getYear())
                .km(car.getKm())
                .ps(car.getPs())
                .fuelType(car.getFuelType())
                .gearbox(car.getGearbox())
                .engineSize(car.getEngineSize())
                .color(car.getColor())
                .awd(car.getAwd())
                .price(car.getPrice())
                .purchasePrice(car.getPurchasePrice())
                .status(car.getStatus().name())
                .publishedAt(car.getPublishedAt())
                .soldAt(car.getSoldAt())
                .daysOnMarket(days)
                .createdAt(car.getCreatedAt())
                .updatedAt(car.getUpdatedAt())
                .build();
    }
}
