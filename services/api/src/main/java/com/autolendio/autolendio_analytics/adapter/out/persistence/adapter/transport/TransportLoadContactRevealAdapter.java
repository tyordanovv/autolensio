package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportLoadContactRevealEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.transport.LoadContactRevealCountProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.TransportLoadContactRevealJpaRepository;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportLoadContactRevealPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class TransportLoadContactRevealAdapter implements TransportLoadContactRevealPort {

    private final TransportLoadContactRevealJpaRepository repository;

    @Override
    public void record(Long loadId, String carrierId) {
        repository.save(TransportLoadContactRevealEntity.builder()
                .loadId(loadId)
                .carrierId(carrierId)
                .revealedAt(Instant.now())
                .build());
    }

    @Override
    public Map<Long, Long> countByLoadIds(Collection<Long> loadIds) {
        if (loadIds.isEmpty()) {
            return Map.of();
        }
        return repository.countGroupedByLoadId(loadIds).stream()
                .collect(Collectors.toMap(
                        LoadContactRevealCountProjection::getLoadId,
                        p -> p.getRevealCount() == null ? 0L : p.getRevealCount()));
    }
}
