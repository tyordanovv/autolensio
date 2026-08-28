package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.port.in.car.EditCarGenerationUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationCommandPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.DuplicateNameException;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin edit of a generation's name and production years, identified by its natural key
 * (make, model, generationName). Active state and image are untouched — those stay on
 * {@link com.autolendio.autolendio_analytics.domain.port.in.car.SetCarGenerationActiveUseCase} /
 * {@link com.autolendio.autolendio_analytics.domain.port.in.car.SetCarGenerationImageUseCase}.
 * Renaming reuses {@code uc_generation} (make, model, generation_name) for collision detection
 * rather than pre-checking, so the DB stays the single source of truth for the constraint.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CarGenerationDetailsService implements EditCarGenerationUseCase {

    private final CarGenerationCommandPort commandPort;

    @Transactional
    @Override
    public CarGeneration edit(String make, String model, String generationName,
                               String newGenerationName, Integer startYear, Integer endYear) {
        String targetName = (newGenerationName == null || newGenerationName.isBlank())
                ? generationName : newGenerationName.trim();
        CarGeneration.create(make, model, targetName, startYear, endYear, null); // validates name/years

        log.info("Editing generation {}/{}/{} -> name={} startYear={} endYear={}",
                make, model, generationName, targetName, startYear, endYear);
        try {
            return commandPort.updateDetails(make, model, generationName, targetName, startYear, endYear)
                    .orElseThrow(() -> new NotFoundException(
                            "Generation not found: %s %s %s".formatted(make, model, generationName)));
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateNameException(
                    "A generation named %s already exists for %s %s".formatted(targetName, make, model));
        }
    }
}
