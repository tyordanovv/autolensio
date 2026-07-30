package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.dealercar;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.DealerCarJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.car.DealerCar;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerCarQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class DealerCarQueryAdapter implements DealerCarQueryPort {

    private final DealerCarJpaRepository repository;

    @Override
    public Optional<DealerCar> findById(Long id) {
        log.debug("Finding dealer car by id: {}", id);
        return repository.findById(id).map(DealerCarEntityMapper::toDomain);
    }

    @Override
    public List<DealerCar> findByUserId(String userId) {
        log.debug("Finding dealer cars for user: {}", userId);
        return repository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(DealerCarEntityMapper::toDomain)
                .toList();
    }

    @Override
    public List<DealerCar> findAll() {
        log.debug("Finding all dealer cars (admin)");
        return repository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(DealerCarEntityMapper::toDomain)
                .toList();
    }
}
