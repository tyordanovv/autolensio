package com.autolendio.autolendio_analytics.domain.port.out.car;

import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;

import java.util.List;
import java.util.Optional;

public interface CarGenerationCommandPort {
    List<CarGeneration> saveAll(List<CarGeneration> generations);

    /**
     * Flips is_active on the generation identified by its natural key
     * (make, model, generationName). Empty if no such generation exists.
     */
    Optional<CarGeneration> setActive(String make, String model, String generationName, boolean active);

    /**
     * Sets (or clears, when null) image_url on the generation identified by its natural key
     * (make, model, generationName). Empty if no such generation exists.
     */
    Optional<CarGeneration> setImageUrl(String make, String model, String generationName, String imageUrl);
}
