package com.autolendio.autolendio_analytics.domain.port.in.car;

import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;

public interface SetCarGenerationActiveUseCase {
    CarGeneration setActive(String make, String model, String generationName, boolean active);
}
