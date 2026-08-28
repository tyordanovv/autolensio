package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin.AddCarGenerationsRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin.OnboardCarModelRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.CarModelResponse;
import com.autolendio.autolendio_analytics.application.dto.carmodel.AddCarGenerationsCommand;
import com.autolendio.autolendio_analytics.application.dto.carmodel.CarModelView;
import com.autolendio.autolendio_analytics.application.dto.carmodel.OnboardCarModelCommand;
import com.autolendio.autolendio_analytics.application.service.admin.CarModelOnboardingService;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.port.in.admin.AddCarGenerationsUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.admin.OnboardCarModelUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Admin onboarding of a car model: creates the scrape endpoint and its generations together
 * (see {@link com.autolendio.autolendio_analytics.application.service.CarModelOnboardingService}).
 * Individual endpoint edits/deletes stay on {@code /api/admin/scrape-endpoints}.
 */
@RestController
@RequestMapping("/api/admin/car-models")
@RequiredArgsConstructor
@Slf4j
public class CarModelAdminController {

    private final OnboardCarModelUseCase onboardCarModelUseCase;
    private final AddCarGenerationsUseCase addCarGenerationsUseCase;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CarModelResponse> onboard(@Valid @RequestBody OnboardCarModelRequest request) {
        log.info("Onboarding model {}/{} ({} generations)",
                request.make(), request.model(), request.generations().size());

        CarModelView view = onboardCarModelUseCase.onboard(toCommand(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(CarModelResponse.from(view));
    }

    /**
     * Adds generations to a model that already has a scrape endpoint. Unlike {@link #onboard},
     * this never creates a scrape endpoint — it 404s if make/model isn't already known, so a
     * genuinely new model still goes through onboarding.
     */
    @PostMapping("/generations")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<CarModelResponse.GenerationResponse>> addGenerations(
            @Valid @RequestBody AddCarGenerationsRequest request) {
        log.info("Adding {} generation(s) to {}/{}",
                request.generations().size(), request.make(), request.model());

        List<CarGeneration> created = addCarGenerationsUseCase.addGenerations(toCommand(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(created.stream().map(this::toResponse).toList());
    }

    private AddCarGenerationsCommand toCommand(AddCarGenerationsRequest request) {
        return AddCarGenerationsCommand.builder()
                .make(request.make())
                .model(request.model())
                .generations(request.generations().stream()
                        .map(g -> OnboardCarModelCommand.GenerationSpec.builder()
                                .generationName(g.generationName())
                                .startYear(g.startYear())
                                .endYear(g.endYear())
                                .imageUrl(g.imageUrl())
                                .build())
                        .toList())
                .build();
    }

    private CarModelResponse.GenerationResponse toResponse(CarGeneration g) {
        return CarModelResponse.GenerationResponse.builder()
                .make(g.make())
                .model(g.model())
                .generationName(g.generationName())
                .startYear(g.startYear())
                .endYear(g.endYear())
                .imageUrl(g.imageUrl())
                .build();
    }

    private OnboardCarModelCommand toCommand(OnboardCarModelRequest request) {
        return OnboardCarModelCommand.builder()
                .url(request.url())
                .make(request.make())
                .model(request.model())
                .generations(request.generations().stream()
                        .map(g -> OnboardCarModelCommand.GenerationSpec.builder()
                                .generationName(g.generationName())
                                .startYear(g.startYear())
                                .endYear(g.endYear())
                                .imageUrl(g.imageUrl())
                                .build())
                        .toList())
                .build();
    }
}
