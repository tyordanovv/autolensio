package com.autolendio.autolendio_analytics.domain.port.in;

import com.autolendio.autolendio_analytics.domain.model.CarGeneration;

public interface SetCarGenerationActiveUseCase {
    CarGeneration setActive(String make, String model, String generationName, boolean active);
}
