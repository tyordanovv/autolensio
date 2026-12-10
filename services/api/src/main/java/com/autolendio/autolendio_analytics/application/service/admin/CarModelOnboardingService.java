package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.carmodel.CarModelView;
import com.autolendio.autolendio_analytics.application.dto.carmodel.OnboardCarModelCommand;
import com.autolendio.autolendio_analytics.application.dto.scrapeendpoint.ScrapeEndpointView;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.model.admin.ScrapeEndpoint;
import com.autolendio.autolendio_analytics.domain.port.in.admin.OnboardCarModelUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.ScrapeEndpointCommandPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.DuplicateNameException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Onboards a car model in one shot: a scrape endpoint (the URL the scraper polls) plus its
 * generations, written together so the scraper never sees an endpoint with no matching
 * car_generations row (the class of bug the Opel Crossland/Grandland typo caused).
 * <p>
 * make/model are snapped to the casing already stored in car_generations so a new model for
 * an existing make can never re-introduce the casing drift V24 cleaned up (GROUP BY make and
 * the {@code co.make = :make} detail-page join are both case-sensitive). For a genuinely new
 * make the trimmed input becomes the canonical spelling — we deliberately do not auto-title-case,
 * so initialisms like BMW and VW keep the casing the admin typed.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CarModelOnboardingService implements OnboardCarModelUseCase {

    private final ScrapeEndpointCommandPort scrapeEndpointCommandPort;
    private final CarGenerationCommandPort generationCommandPort;
    private final CarGenerationQueryPort generationQueryPort;

    @Transactional
    @Override
    public CarModelView onboard(OnboardCarModelCommand command) {
        if (command.generations() == null || command.generations().isEmpty()) {
            throw new IllegalArgumentException("At least one generation is required");
        }

        List<CarGeneration> existing = generationQueryPort.findAllGenerations();
        String make = canonicalMake(existing, command.make());
        String model = canonicalModel(existing, make, command.model());

        log.info("Onboarding model {}/{} with {} generation(s)", make, model, command.generations().size());

        List<CarGeneration> toCreate = command.generations().stream()
                .map(g -> CarGeneration.create(make, model, g.generationName(), g.startYear(), g.endYear(), g.imageUrl()))
                .toList();

        ScrapeEndpoint endpoint = ScrapeEndpoint.create(command.url(), make, model);

        try {
            ScrapeEndpoint savedEndpoint = scrapeEndpointCommandPort.save(endpoint);
            List<CarGeneration> savedGenerations = generationCommandPort.saveAll(toCreate);

            return CarModelView.builder()
                    // generations were just created for this make/model, so the endpoint
                    // is guaranteed to have a matching generation.
                    .endpoint(ScrapeEndpointView.from(savedEndpoint, true))
                    .generations(savedGenerations)
                    .build();
        } catch (DataIntegrityViolationException ex) {
            // Unique violations: scrape_endpoints.url (uk_scrape_endpoints_url) or
            // car_generations (make, model, generation_name) (uc_generation).
            throw new DuplicateNameException(
                    "A scrape endpoint or generation for %s %s already exists".formatted(make, model));
        }
    }

    /** Existing casing for this make if car_generations already knows it, else the trimmed input. */
    private String canonicalMake(List<CarGeneration> existing, String inputMake) {
        if (inputMake == null || inputMake.isBlank()) {
            throw new IllegalArgumentException("Make cannot be blank");
        }
        return existing.stream()
                .map(CarGeneration::make)
                .filter(m -> m.equalsIgnoreCase(inputMake.trim()))
                .findFirst()
                .orElse(inputMake.trim());
    }

    /** Existing casing for this (make, model) if known, else the trimmed input. */
    private String canonicalModel(List<CarGeneration> existing, String canonicalMake, String inputModel) {
        if (inputModel == null || inputModel.isBlank()) {
            throw new IllegalArgumentException("Model cannot be blank");
        }
        return existing.stream()
                .filter(g -> g.make().equalsIgnoreCase(canonicalMake) && g.model().equalsIgnoreCase(inputModel.trim()))
                .map(CarGeneration::model)
                .findFirst()
                .orElse(inputModel.trim());
    }
}
