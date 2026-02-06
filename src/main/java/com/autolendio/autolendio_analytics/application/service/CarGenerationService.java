package com.autolendio.autolendio_analytics.application.service;

import com.autolendio.autolendio_analytics.application.dto.dashboard.CarGenerationDto;
import com.autolendio.autolendio_analytics.domain.port.in.FetchCarGenerationsUseCase;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CarGenerationService {

    private final FetchCarGenerationsUseCase fetchCarGenerationsUseCase;

    public CarGenerationDto validateCombination(String make, String model, String generation) {
        return fetchCarGenerationsUseCase.fetchOne(make, model, generation)
                .orElseThrow(() -> new ConstraintViolationException(
                        "Invalid combination: " + make + " " + model + " " + generation, null
                ));
    }
}