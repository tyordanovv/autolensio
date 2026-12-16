package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.TransportLoadJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportLoadQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class TransportLoadQueryAdapter implements TransportLoadQueryPort {

    private final TransportLoadJpaRepository repository;

    @Override
    public Optional<TransportLoad> findById(Long id) {
        return repository.findById(id).map(TransportLoadEntityMapper::toDomain);
    }

    @Override
    public List<TransportLoad> findByDealerId(String dealerId) {
        return repository.findByDealerId(dealerId).stream().map(TransportLoadEntityMapper::toDomain).toList();
    }

    @Override
    public List<TransportLoad> findOpenWithPickupOnOrAfter(LocalDate today) {
        return repository.findByClosedAtIsNullAndPickupToGreaterThanEqual(today).stream()
                .map(TransportLoadEntityMapper::toDomain)
                .toList();
    }
}
