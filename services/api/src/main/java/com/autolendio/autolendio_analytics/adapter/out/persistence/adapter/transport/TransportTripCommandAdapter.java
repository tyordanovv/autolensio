package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportTripEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.TransportTripJpaRepository;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.TransportTripStopJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportTripCommandPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class TransportTripCommandAdapter implements TransportTripCommandPort {

    private final TransportTripJpaRepository tripRepository;
    private final TransportTripStopJpaRepository stopRepository;

    /**
     * Stops are replaced wholesale rather than diffed: a trip is edited as one form (the whole
     * route at once), there is no partial-stop-edit use case, and at a handful of stops per
     * trip delete-then-reinsert is simpler than a diff with no measurable cost. The delete must
     * be the repository's bulk statement, which runs before the inserts; see deleteByTripId and
     * TransportTripPersistenceIT.
     */
    @Override
    @Transactional
    public TransportTrip save(TransportTrip trip) {
        log.debug("Saving trip for carrier: {}", trip.getCarrierId());

        TransportTripEntity saved = tripRepository.save(TransportTripEntityMapper.toEntity(trip));

        stopRepository.deleteByTripId(saved.getId());
        stopRepository.saveAll(TransportTripEntityMapper.toStopEntities(trip, saved.getId()));

        return TransportTripEntityMapper.toDomain(saved, stopRepository.findByTripIdOrderByPosition(saved.getId()));
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        log.debug("Deleting trip: {}", id);
        // transport_trip_stops has ON DELETE CASCADE on trip_id, so the stop rows go with it.
        tripRepository.deleteById(id);
    }
}
