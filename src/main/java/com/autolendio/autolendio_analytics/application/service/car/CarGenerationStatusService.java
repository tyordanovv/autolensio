package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.port.in.car.SetCarGenerationActiveUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationCommandPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin activation/deactivation of a single generation, identified by its natural key
 * (make, model, generationName). Deactivation only hides the generation from the public
 * catalog ({@code GET /api/v1/car-generations} for non-admins); it does not delete any
 * offers or block admins from seeing it.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CarGenerationStatusService implements SetCarGenerationActiveUseCase {

    private final CarGenerationCommandPort commandPort;

    @Transactional
    @Override
    public CarGeneration setActive(String make, String model, String generationName, boolean active) {
        log.info("Setting generation {}/{}/{} active={}", make, model, generationName, active);
        return commandPort.setActive(make, model, generationName, active)
                .orElseThrow(() -> new NotFoundException(
                        "Generation not found: %s %s %s".formatted(make, model, generationName)));
    }
}
