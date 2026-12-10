package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.generation;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarGenerationEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarGenerationJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CarGenerationPersistenceAdapter implements CarGenerationQueryPort, CarGenerationCommandPort {

    private final CarGenerationJpaRepository repository;

    @Override
    public List<CarGeneration> findAllGenerations() {
        return repository.findAll().stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<CarGeneration> findActiveGenerations() {
        return repository.findByActiveTrue().stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Optional<CarGeneration> findGeneration(String make, String model, String generationName) {
        return repository.findByMakeAndModelAndGenerationName(make, model, generationName)
                .map(this::toDomain);
    }

    @Override
    public List<CarGeneration> saveAll(List<CarGeneration> generations) {
        List<CarGenerationEntity> entities = generations.stream()
                .map(this::toEntity)
                .toList();
        return repository.saveAll(entities).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Optional<CarGeneration> setActive(String make, String model, String generationName, boolean active) {
        return repository.findByMakeAndModelAndGenerationName(make, model, generationName)
                .map(entity -> {
                    entity.setActive(active);
                    return toDomain(repository.save(entity));
                });
    }

    @Override
    public Optional<CarGeneration> setImageUrl(String make, String model, String generationName, String imageUrl) {
        return repository.findByMakeAndModelAndGenerationName(make, model, generationName)
                .map(entity -> {
                    entity.setImageUrl(imageUrl);
                    return toDomain(repository.save(entity));
                });
    }

    @Override
    public Optional<CarGeneration> updateDetails(String make, String model, String generationName,
                                                  String newGenerationName, Integer startYear, Integer endYear) {
        return repository.findByMakeAndModelAndGenerationName(make, model, generationName)
                .map(entity -> {
                    entity.setGenerationName(newGenerationName);
                    entity.setStartYear(startYear);
                    entity.setEndYear(endYear);
                    // flush now so a rename colliding with uc_generation surfaces here, inside
                    // the caller's try/catch, rather than at commit after the method returned.
                    return toDomain(repository.saveAndFlush(entity));
                });
    }

    private CarGeneration toDomain(CarGenerationEntity e) {
        return new CarGeneration(
                e.getMake(),
                e.getModel(),
                e.getGenerationName(),
                e.getStartYear(),
                e.getEndYear(),
                e.isActive(),
                e.getImageUrl()
        );
    }

    private CarGenerationEntity toEntity(CarGeneration g) {
        return CarGenerationEntity.builder()
                .make(g.make())
                .model(g.model())
                .generationName(g.generationName())
                .startYear(g.startYear())
                .endYear(g.endYear())
                .active(g.active())
                .imageUrl(g.imageUrl())
                .build();
    }
}
