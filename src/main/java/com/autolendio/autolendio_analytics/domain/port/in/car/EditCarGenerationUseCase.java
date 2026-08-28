package com.autolendio.autolendio_analytics.domain.port.in.car;

import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;

public interface EditCarGenerationUseCase {
    CarGeneration edit(String make, String model, String generationName,
                        String newGenerationName, Integer startYear, Integer endYear);
}
