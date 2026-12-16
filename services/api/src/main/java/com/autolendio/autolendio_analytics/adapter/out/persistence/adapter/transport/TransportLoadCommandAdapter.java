package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportLoadEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.TransportLoadCarJpaRepository;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.TransportLoadJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportLoadCommandPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class TransportLoadCommandAdapter implements TransportLoadCommandPort {

    private final TransportLoadJpaRepository repository;
    private final TransportLoadCarJpaRepository carRepository;

    /**
     * The car lines are replaced wholesale, like a trip's stops (TransportTripCommandAdapter): a
     * load is saved as one form, and a close rewrites the same lines. The delete is the
     * repository's bulk statement, so it runs before the inserts; see TransportLoadPersistenceIT.
     */
    @Override
    @Transactional
    public TransportLoad save(TransportLoad load) {
        log.debug("Saving load for dealer: {}", load.getDealerId());

        TransportLoadEntity saved = repository.save(TransportLoadEntityMapper.toEntity(load));

        carRepository.deleteByLoadId(saved.getId());
        carRepository.saveAll(TransportLoadEntityMapper.toCarEntities(load, saved.getId()));

        return TransportLoadEntityMapper.toDomain(saved, carRepository.findByLoadIdOrderByPosition(saved.getId()));
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        log.debug("Deleting load: {}", id);
        // transport_load_cars and transport_load_contact_reveals both have ON DELETE CASCADE on load_id.
        repository.deleteById(id);
    }
}
