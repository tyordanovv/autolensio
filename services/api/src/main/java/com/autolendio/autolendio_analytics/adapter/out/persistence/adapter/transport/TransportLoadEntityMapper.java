package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportLoadCarEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportLoadEntity;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;

import java.util.List;
import java.util.stream.IntStream;

final class TransportLoadEntityMapper {

    private TransportLoadEntityMapper() {}

    static TransportLoad toDomain(TransportLoadEntity e, List<TransportLoadCarEntity> carEntities) {
        List<TransportLoad.LoadCar> cars = carEntities.stream()
                .map(c -> new TransportLoad.LoadCar(c.getDescription(), c.getYear(), c.getCount(), c.getDrivable()))
                .toList();

        return TransportLoad.builder()
                .id(e.getId())
                .dealerId(e.getDealerId())
                .fromCountry(e.getFromCountry())
                .fromCity(e.getFromCity())
                .toCountry(e.getToCountry())
                .toCity(e.getToCity())
                .pickupFrom(e.getPickupFrom())
                .pickupTo(e.getPickupTo())
                .cars(cars)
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
                .pricePerCar(d.getPricePerCar())
                .closedAt(d.getClosedAt())
                .createdAt(d.getCreatedAt())
                .updatedAt(d.getUpdatedAt())
                .build();
    }

    /** {@code loadId} is set by the caller once the load row has an id; position is the list order. */
    static List<TransportLoadCarEntity> toCarEntities(TransportLoad d, Long loadId) {
        List<TransportLoad.LoadCar> cars = d.getCars();
        return IntStream.range(0, cars.size())
                .mapToObj(i -> TransportLoadCarEntity.builder()
                        .loadId(loadId)
                        .position(i)
                        .description(cars.get(i).description())
                        .year(cars.get(i).year())
                        .count(cars.get(i).count())
                        .drivable(cars.get(i).drivable())
                        .build())
                .toList();
    }
}
