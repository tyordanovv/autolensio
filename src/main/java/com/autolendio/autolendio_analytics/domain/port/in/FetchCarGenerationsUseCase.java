package com.autolendio.autolendio_analytics.domain.port.in;

import com.autolendio.autolendio_analytics.application.dto.dashboard.CarGenerationDto;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface FetchCarGenerationsUseCase {
    Map<String, Map<String, List<CarGenerationDto>>> fetchAll();
    Optional<CarGenerationDto> fetchOne(String make, String model, String generationName);
}