package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.application.dto.dashboard.CarGenerationDto;
import com.autolendio.autolendio_analytics.domain.port.in.FetchCarGenerationsUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/car-generations")
@RequiredArgsConstructor
public class CarGenerationController {

    private final FetchCarGenerationsUseCase useCase;

    @GetMapping
    public Map<String, Map<String, List<CarGenerationDto>>> getAll() {
        return useCase.fetchAll();
    }
}