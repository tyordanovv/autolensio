package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.application.dto.dashboard.CarGenerationDto;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.port.in.car.FetchCarGenerationsUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FetchCarGenerationsService implements FetchCarGenerationsUseCase {

    private final CarGenerationQueryPort queryPort;

    @Override
    public Map<String, Map<String, List<CarGenerationDto>>> fetchAll(boolean includeInactive) {
        List<CarGeneration> generations = includeInactive
                ? queryPort.findAllGenerations()
                : queryPort.findActiveGenerations();
        return generations.stream()
                .collect(Collectors.groupingBy(
                        CarGeneration::make,
                        Collectors.groupingBy(
                                CarGeneration::model,
                                Collectors.mapping(this::toDto, Collectors.toList())
                        )
                ));
    }

    @Override
    public Optional<CarGenerationDto> fetchOne(String make, String model, String generationName) {
        return queryPort.findGeneration(make, model, generationName).map(this::toDto);
    }

    private CarGenerationDto toDto(CarGeneration g) {
        return new CarGenerationDto(
                g.generationName(),
                g.startYear(),
                g.endYear(),
                g.active(),
                g.imageUrl()
        );
    }
}
