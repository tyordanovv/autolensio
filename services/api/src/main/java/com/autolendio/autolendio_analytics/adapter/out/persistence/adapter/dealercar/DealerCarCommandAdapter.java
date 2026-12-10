package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.dealercar;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.DealerCarJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.car.DealerCar;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerCarCommandPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class DealerCarCommandAdapter implements DealerCarCommandPort {

    private final DealerCarJpaRepository repository;

    @Override
    public DealerCar save(DealerCar dealerCar) {
        log.debug("Saving dealer car for user '{}'", dealerCar.getUserId());
        return DealerCarEntityMapper.toDomain(
                repository.save(DealerCarEntityMapper.toEntity(dealerCar))
        );
    }
}
