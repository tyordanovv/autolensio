package com.autolendio.autolendio_analytics.domain.port.out.car;

import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;

import java.util.List;
import java.util.Optional;

public interface CarGenerationQueryPort {
    List<CarGeneration> findAllGenerations();
    List<CarGeneration> findActiveGenerations();
    Optional<CarGeneration> findGeneration(String make, String model, String generationName);
}
