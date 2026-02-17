package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.SaveConfigurationRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.CarModelAnalyticsResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.ConfigurationResponse;
import com.autolendio.autolendio_analytics.application.dto.model.configuration.SaveConfigurationCommand;
import com.autolendio.autolendio_analytics.application.service.AnalyticsConfigurationService;
import com.autolendio.autolendio_analytics.application.service.ModelAnalyticsQueryService;
import com.autolendio.autolendio_analytics.domain.model.AnalyticsConfiguration;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/analytics-configurations")
@RequiredArgsConstructor
@Slf4j
public class AnalyticsConfigurationController {

    private final AnalyticsConfigurationService configurationService;
    private final ModelAnalyticsQueryService analyticsQueryService;

    @PostMapping
    public ResponseEntity<ConfigurationResponse> createConfiguration(
            @Valid @RequestBody SaveConfigurationRequest request,
            @AuthenticationPrincipal String userId
    ) {
        log.info("Creating configuration '{}' for user '{}'", request.configurationName(), userId);

        SaveConfigurationCommand command = SaveConfigurationCommand.builder()
                .userId(userId)
                .configurationName(request.configurationName())
                .make(request.make())
                .model(request.model())
                .generation(request.generation())
                .minPs(request.minPs())
                .maxPs(request.maxPs())
                .minYear(request.minYear())
                .maxYear(request.maxYear())
                .minKm(request.minKm())
                .maxKm(request.maxKm())
                .fuel(request.fuel())
                .build();

        AnalyticsConfiguration saved = configurationService.save(command);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ConfigurationResponse.from(saved));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ConfigurationResponse> updateConfiguration(
            @PathVariable Long id,
            @Valid @RequestBody SaveConfigurationRequest request,
            @AuthenticationPrincipal String userId
    ) {
        log.info("Updating configuration '{}' for user '{}'", id, userId);

        SaveConfigurationCommand command = SaveConfigurationCommand.builder()
                .id(id)
                .userId(userId)
                .configurationName(request.configurationName())
                .make(request.make())
                .model(request.model())
                .generation(request.generation())
                .minPs(request.minPs())
                .maxPs(request.maxPs())
                .minYear(request.minYear())
                .maxYear(request.maxYear())
                .minKm(request.minKm())
                .maxKm(request.maxKm())
                .fuel(request.fuel())
                .build();

        AnalyticsConfiguration updated = configurationService.save(command);
        return ResponseEntity.ok(ConfigurationResponse.from(updated));
    }

    @GetMapping
    public ResponseEntity<List<ConfigurationResponse>> getUserConfigurations(
            @AuthenticationPrincipal String userId
    ) {
        log.info("Fetching configurations for user '{}'", userId);

        List<ConfigurationResponse> configurations = configurationService.getUserConfigurations(userId)
                .stream()
                .map(ConfigurationResponse::from)
                .toList();

        return ResponseEntity.ok(configurations);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteConfiguration(
            @PathVariable Long id,
            @AuthenticationPrincipal String userId
    ) {
        log.info("Deleting configuration '{}' for user '{}'", id, userId);
        configurationService.delete(id, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/analytics")
    public ResponseEntity<CarModelAnalyticsResponse> getAnalyticsFromConfiguration(
            @PathVariable Long id,
            @AuthenticationPrincipal String userId
    ) {
        return configurationService.getById(id)
                .filter(config -> config.getUserId().equals(userId))
                .map(AnalyticsConfiguration::toAnalyticsQuery)
                .map(analyticsQueryService::getModelAnalytics)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}