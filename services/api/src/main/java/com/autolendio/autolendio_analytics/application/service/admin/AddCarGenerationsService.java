package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.carmodel.AddCarGenerationsCommand;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.port.in.admin.AddCarGenerationsUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.DuplicateNameException;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Adds one or more generations to a model that has already been onboarded (i.e. already has at
 * least one car_generations row) — the counterpart to {@link CarModelOnboardingService} for a
 * model that already has its scrape endpoint. Deliberately requires an existing match on both
 * make and model rather than falling back to the trimmed input like onboarding does: a genuinely
 * new model must go through {@code POST /api/admin/car-models} so the scraper never ends up with
 * an endpoint-less generation or a generation-less endpoint.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AddCarGenerationsService implements AddCarGenerationsUseCase {

    private final CarGenerationCommandPort generationCommandPort;
    private final CarGenerationQueryPort generationQueryPort;

    @Transactional
    @Override
    public List<CarGeneration> addGenerations(AddCarGenerationsCommand command) {
        if (command.generations() == null || command.generations().isEmpty()) {
            throw new IllegalArgumentException("At least one generation is required");
        }

        List<CarGeneration> existing = generationQueryPort.findAllGenerations();
        String make = existingMake(existing, command.make());
        String model = existingModel(existing, make, command.model());

        log.info("Adding {} generation(s) to {}/{}", command.generations().size(), make, model);

        List<CarGeneration> toCreate = command.generations().stream()
                .map(g -> CarGeneration.create(make, model, g.generationName(), g.startYear(), g.endYear(), g.imageUrl()))
                .toList();

        try {
            return generationCommandPort.saveAll(toCreate);
        } catch (DataIntegrityViolationException ex) {
            // uc_generation (make, model, generation_name)
            throw new DuplicateNameException(
                    "A generation with that name already exists for %s %s".formatted(make, model));
        }
    }

    private String existingMake(List<CarGeneration> existing, String inputMake) {
        if (inputMake == null || inputMake.isBlank()) {
            throw new IllegalArgumentException("Make cannot be blank");
        }
        return existing.stream()
                .map(CarGeneration::make)
                .filter(m -> m.equalsIgnoreCase(inputMake.trim()))
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Unknown make %s — onboard it as a new model first".formatted(inputMake.trim())));
    }

    private String existingModel(List<CarGeneration> existing, String make, String inputModel) {
        if (inputModel == null || inputModel.isBlank()) {
            throw new IllegalArgumentException("Model cannot be blank");
        }
        return existing.stream()
                .filter(g -> g.make().equalsIgnoreCase(make) && g.model().equalsIgnoreCase(inputModel.trim()))
                .map(CarGeneration::model)
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Unknown model %s %s — onboard it as a new model first".formatted(make, inputModel.trim())));
    }
}
