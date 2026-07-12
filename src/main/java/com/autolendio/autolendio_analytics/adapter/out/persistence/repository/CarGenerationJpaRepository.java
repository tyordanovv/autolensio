package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarGenerationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CarGenerationJpaRepository
        extends JpaRepository<CarGenerationEntity, Long> {

    /**
     * Find a car generation by make, model, and generation name.
     * Used for validation of model analytics requests and status toggles.
     */
    Optional<CarGenerationEntity> findByMakeAndModelAndGenerationName(
            String make, String model, String generationName
    );

    /** Only generations flagged active — the public catalog view. */
    List<CarGenerationEntity> findByActiveTrue();
}
