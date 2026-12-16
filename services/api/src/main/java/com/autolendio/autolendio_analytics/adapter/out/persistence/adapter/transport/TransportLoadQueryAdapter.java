package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportLoadCarEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportLoadEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.TransportLoadCarJpaRepository;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.TransportLoadJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportLoadQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class TransportLoadQueryAdapter implements TransportLoadQueryPort {

    private final TransportLoadJpaRepository repository;
    private final TransportLoadCarJpaRepository carRepository;

    @Override
    public Optional<TransportLoad> findById(Long id) {
        return repository.findById(id)
                .map(load -> TransportLoadEntityMapper.toDomain(load, carRepository.findByLoadIdOrderByPosition(id)));
    }

    @Override
    public List<TransportLoad> findByDealerId(String dealerId) {
        return assemble(repository.findByDealerId(dealerId));
    }

    @Override
    public List<TransportLoad> findOpenWithPickupOnOrAfter(LocalDate today) {
        return assemble(repository.findByClosedAtIsNullAndPickupToGreaterThanEqual(today));
    }

    /** One batched query for the cars of the whole list, grouped in Java, instead of one per load. */
    private List<TransportLoad> assemble(List<TransportLoadEntity> loads) {
        if (loads.isEmpty()) {
            return List.of();
        }

        List<Long> loadIds = loads.stream().map(TransportLoadEntity::getId).toList();
        Map<Long, List<TransportLoadCarEntity>> carsByLoadId = carRepository
                .findByLoadIdInOrderByLoadIdAscPositionAsc(loadIds).stream()
                .collect(Collectors.groupingBy(TransportLoadCarEntity::getLoadId));

        return loads.stream()
                .map(load -> TransportLoadEntityMapper.toDomain(load, carsByLoadId.getOrDefault(load.getId(), List.of())))
                .toList();
    }
}
