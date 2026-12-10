package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportContactRevealEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.transport.TripContactRevealCountProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.TransportContactRevealJpaRepository;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportContactRevealPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class TransportContactRevealAdapter implements TransportContactRevealPort {

    private final TransportContactRevealJpaRepository repository;

    @Override
    public void record(Long tripId, String dealerId) {
        repository.save(TransportContactRevealEntity.builder()
                .tripId(tripId)
                .dealerId(dealerId)
                .revealedAt(Instant.now())
                .build());
    }

    @Override
    public Map<Long, Long> countByTripIds(Collection<Long> tripIds) {
        if (tripIds.isEmpty()) {
            return Map.of();
        }
        return repository.countGroupedByTripId(tripIds).stream()
                .collect(Collectors.toMap(
                        TripContactRevealCountProjection::getTripId,
                        p -> p.getRevealCount() == null ? 0L : p.getRevealCount()));
    }
}
