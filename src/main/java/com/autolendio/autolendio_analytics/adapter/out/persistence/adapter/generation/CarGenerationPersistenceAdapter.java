package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.generation;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarGenerationEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarGenerationJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.CarGeneration;
import com.autolendio.autolendio_analytics.domain.port.out.CarGenerationQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CarGenerationPersistenceAdapter implements CarGenerationQueryPort {

    private final CarGenerationJpaRepository repository;

    @Override
    public List<CarGeneration> findAllGenerations() {
        return repository.findAll().stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Optional<CarGeneration> findGeneration(String make, String model, String generationName) {
        return repository.findByMakeAndModelAndGenerationName(make, model, generationName)
                .map(this::toDomain);
    }

    private CarGeneration toDomain(CarGenerationEntity e) {
        return new CarGeneration(
                e.getMake(),
                e.getModel(),
                e.getGenerationName(),
                e.getStartYear(),
                e.getEndYear()
        );
    }
}