package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.DealerCar;

import java.util.List;
import java.util.Optional;

public interface DealerCarQueryPort {
    Optional<DealerCar> findById(Long id);
    List<DealerCar> findByUserId(String userId);
    List<DealerCar> findAll();
}
