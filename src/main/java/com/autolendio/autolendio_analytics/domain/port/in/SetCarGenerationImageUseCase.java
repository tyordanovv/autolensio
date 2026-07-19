package com.autolendio.autolendio_analytics.domain.port.in;

import com.autolendio.autolendio_analytics.domain.model.CarGeneration;

public interface SetCarGenerationImageUseCase {
    CarGeneration setImageUrl(String make, String model, String generationName, String imageUrl);
}
