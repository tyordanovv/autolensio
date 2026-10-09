package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportTripEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportTripStopEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.TransportTripJpaRepository;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.TransportTripStopJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportTripQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class TransportTripQueryAdapter implements TransportTripQueryPort {

    private final TransportTripJpaRepository tripRepository;
    private final TransportTripStopJpaRepository stopRepository;

    @Override
    public Optional<TransportTrip> findById(Long id) {
        return tripRepository.findById(id)
                .map(trip -> TransportTripEntityMapper.toDomain(trip, stopRepository.findByTripIdOrderByPosition(id)));
    }

    @Override
    public List<TransportTrip> findByCarrierId(String carrierId) {
        return assemble(tripRepository.findByCarrierId(carrierId));
    }

    @Override
    public List<TransportTrip> findDepartingOnOrAfter(LocalDate after) {
        return assemble(tripRepository.findByDepartureDateGreaterThanEqual(after));
    }

    /** One batched stop query for the whole trip list, grouped in Java, instead of one per trip. */
    private List<TransportTrip> assemble(List<TransportTripEntity> trips) {
        if (trips.isEmpty()) {
            return List.of();
        }

        List<Long> tripIds = trips.stream().map(TransportTripEntity::getId).toList();
        Map<Long, List<TransportTripStopEntity>> stopsByTripId = stopRepository
                .findByTripIdInOrderByTripIdAscPositionAsc(tripIds).stream()
                .collect(Collectors.groupingBy(TransportTripStopEntity::getTripId));

        return trips.stream()
                .map(trip -> TransportTripEntityMapper.toDomain(trip, stopsByTripId.getOrDefault(trip.getId(), List.of())))
                .toList();
    }
}
