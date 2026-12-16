package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport;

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

    @Override
    @Transactional
    public TransportLoad save(TransportLoad load) {
        log.debug("Saving load for dealer: {}", load.getDealerId());
        return TransportLoadEntityMapper.toDomain(repository.save(TransportLoadEntityMapper.toEntity(load)));
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        log.debug("Deleting load: {}", id);
        // transport_load_contact_reveals has ON DELETE CASCADE on load_id.
        repository.deleteById(id);
    }
}
