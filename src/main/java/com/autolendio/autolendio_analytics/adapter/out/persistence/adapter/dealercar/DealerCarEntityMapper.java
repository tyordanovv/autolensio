package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.dealercar;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.DealerCarEntity;
import com.autolendio.autolendio_analytics.domain.model.car.DealerCar;

final class DealerCarEntityMapper {

    private DealerCarEntityMapper() {}

    static DealerCar toDomain(DealerCarEntity entity) {
        return DealerCar.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .make(entity.getMake())
                .model(entity.getModel())
                .generation(entity.getGeneration())
                .year(entity.getYear())
                .km(entity.getKm())
                .ps(entity.getPs())
                .fuelType(entity.getFuelType())
                .gearbox(entity.getGearbox())
                .engineSize(entity.getEngineSize())
                .color(entity.getColor())
                .awd(entity.getAwd())
                .price(entity.getPrice())
                .purchasePrice(entity.getPurchasePrice())
                .status(entity.getStatus())
                .publishedAt(entity.getPublishedAt())
                .soldAt(entity.getSoldAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    static DealerCarEntity toEntity(DealerCar domain) {
        return DealerCarEntity.builder()
                .id(domain.getId())
                .userId(domain.getUserId())
                .make(domain.getMake())
                .model(domain.getModel())
                .generation(domain.getGeneration())
                .year(domain.getYear())
                .km(domain.getKm())
                .ps(domain.getPs())
                .fuelType(domain.getFuelType())
                .gearbox(domain.getGearbox())
                .engineSize(domain.getEngineSize())
                .color(domain.getColor())
                .awd(domain.getAwd())
                .price(domain.getPrice())
                .purchasePrice(domain.getPurchasePrice())
                .status(domain.getStatus())
                .publishedAt(domain.getPublishedAt())
                .soldAt(domain.getSoldAt())
                .createdAt(domain.getCreatedAt())
                .updatedAt(domain.getUpdatedAt())
                .build();
    }
}
