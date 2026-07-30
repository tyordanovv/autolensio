package com.autolendio.autolendio_analytics.domain.port.in.car;

import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;

public interface SetCarGenerationImageUseCase {
    CarGeneration setImageUrl(String make, String model, String generationName, String imageUrl);
}
