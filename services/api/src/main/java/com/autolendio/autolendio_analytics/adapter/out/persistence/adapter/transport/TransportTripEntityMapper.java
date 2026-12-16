package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportTripEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportTripStopEntity;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;

import java.util.List;

final class TransportTripEntityMapper {

    private TransportTripEntityMapper() {}

    static TransportTrip toDomain(TransportTripEntity entity, List<TransportTripStopEntity> stopEntities) {
        List<TransportTrip.TripStop> stops = stopEntities.stream()
                .map(s -> new TransportTrip.TripStop(s.getPosition(), s.getCountryCode(), s.getCity()))
                .toList();

        return TransportTrip.builder()
                .id(entity.getId())
                .carrierId(entity.getCarrierId())
                .stops(stops)
                .departureDate(entity.getDepartureDate())
                .freeSpots(entity.getFreeSpots())
                .capacity(entity.getCapacity())
                .active(entity.isActive())
                .pricePerCar(entity.getPricePerCar())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    static TransportTripEntity toEntity(TransportTrip domain) {
        return TransportTripEntity.builder()
                .id(domain.getId())
                .carrierId(domain.getCarrierId())
                .departureDate(domain.getDepartureDate())
                .freeSpots(domain.getFreeSpots())
                .capacity(domain.getCapacity())
                .active(domain.isActive())
                .pricePerCar(domain.getPricePerCar())
                .createdAt(domain.getCreatedAt())
                .updatedAt(domain.getUpdatedAt())
                .build();
    }

    /** {@code tripId} is set by the caller once the trip row has an id. */
    static List<TransportTripStopEntity> toStopEntities(TransportTrip domain, Long tripId) {
        return domain.getStops().stream()
                .map(s -> TransportTripStopEntity.builder()
                        .tripId(tripId)
                        .position(s.position())
                        .countryCode(s.countryCode())
                        .city(s.city())
                        .build())
                .toList();
    }
}
