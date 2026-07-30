package com.autolendio.autolendio_analytics.domain.port.in.car;

import com.autolendio.autolendio_analytics.application.dto.dashboard.CarGenerationDto;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface FetchCarGenerationsUseCase {
    /**
     * @param includeInactive when false, only active generations are returned (public catalog);
     *                        when true, inactive ones are included too (admin management view).
     */
    Map<String, Map<String, List<CarGenerationDto>>> fetchAll(boolean includeInactive);

    Optional<CarGenerationDto> fetchOne(String make, String model, String generationName);
}
