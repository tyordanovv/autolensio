package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.CarModelAnalyticsResponse;
import com.autolendio.autolendio_analytics.application.dto.dashboard.CarGenerationDto;
import com.autolendio.autolendio_analytics.application.dto.model.ModelAnalyticsQuery;
import com.autolendio.autolendio_analytics.application.service.CarGenerationService;
import com.autolendio.autolendio_analytics.application.service.ModelAnalyticsQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cars")
@RequiredArgsConstructor
@Slf4j
public class CarModelAnalyticsController {

    private final CarGenerationService carGenerationService;
    private final ModelAnalyticsQueryService analyticsQueryService;

    @GetMapping("/{make}/{model}/{generation}")
    public ResponseEntity<CarModelAnalyticsResponse> getModelAnalytics(
            @PathVariable String make,
            @PathVariable String model,
            @PathVariable String generation,
            @RequestParam(required = false) Integer minPs,
            @RequestParam(required = false) Integer maxPs,
            @RequestParam(required = false) Integer minYear,
            @RequestParam(required = false) Integer maxYear,
            @RequestParam(required = false) String fuel
    ) {
        CarGenerationDto generationDto = carGenerationService.validateCombination(make, model, generation);

        int effectiveMinYear = minYear != null ? minYear : generationDto.startYear();
        int effectiveMaxYear = maxYear != null ? maxYear : generationDto.endYear();

        ModelAnalyticsQuery query = new ModelAnalyticsQuery(
                make,
                model,
                generation,
                minPs,
                maxPs,
                effectiveMinYear,
                effectiveMaxYear,
                fuel
        );

        CarModelAnalyticsResponse response = analyticsQueryService.getModelAnalytics(query);
        return ResponseEntity.ok(response);
    }
}