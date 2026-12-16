package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportLoadEntity;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;

final class TransportLoadEntityMapper {

    private TransportLoadEntityMapper() {}

    static TransportLoad toDomain(TransportLoadEntity e) {
        return TransportLoad.builder()
                .id(e.getId())
                .dealerId(e.getDealerId())
                .fromCountry(e.getFromCountry())
                .fromCity(e.getFromCity())
                .toCountry(e.getToCountry())
                .toCity(e.getToCity())
                .pickupFrom(e.getPickupFrom())
                .pickupTo(e.getPickupTo())
                .carDescription(e.getCarDescription())
                .carYear(e.getCarYear())
                .carCount(e.getCarCount())
                .pricePerCar(e.getPricePerCar())
                .closedAt(e.getClosedAt())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    static TransportLoadEntity toEntity(TransportLoad d) {
        return TransportLoadEntity.builder()
                .id(d.getId())
                .dealerId(d.getDealerId())
                .fromCountry(d.getFromCountry())
                .fromCity(d.getFromCity())
                .toCountry(d.getToCountry())
                .toCity(d.getToCity())
                .pickupFrom(d.getPickupFrom())
                .pickupTo(d.getPickupTo())
                .carDescription(d.getCarDescription())
                .carYear(d.getCarYear())
                .carCount(d.getCarCount())
                .pricePerCar(d.getPricePerCar())
                .closedAt(d.getClosedAt())
                .createdAt(d.getCreatedAt())
                .updatedAt(d.getUpdatedAt())
                .build();
    }
}
