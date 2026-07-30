package com.autolendio.autolendio_analytics.domain.port.out.car;

import com.autolendio.autolendio_analytics.domain.model.car.DealerCar;

import java.util.List;
import java.util.Optional;

public interface DealerCarQueryPort {
    Optional<DealerCar> findById(Long id);
    List<DealerCar> findByUserId(String userId);
    List<DealerCar> findAll();
}
