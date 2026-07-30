package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.analytics.SaveConfigurationRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.CarModelAnalyticsResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.analytics.ConfigurationResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.model.ModelAnalyticsQuery;
import com.autolendio.autolendio_analytics.application.dto.model.configuration.SaveConfigurationCommand;
import com.autolendio.autolendio_analytics.application.mapper.AnalyticsConfigurationMapper;
import com.autolendio.autolendio_analytics.domain.port.in.analytics.AnalyticsConfigurationUseCase;
import com.autolendio.autolendio_analytics.application.service.analytics.ModelAnalyticsQueryService;
import com.autolendio.autolendio_analytics.domain.model.analytics.AnalyticsConfiguration;
import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;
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

    private final AnalyticsConfigurationUseCase configurationService;
    private final ModelAnalyticsQueryService analyticsQueryService;

    @PostMapping
    public ResponseEntity<ConfigurationResponse> createConfiguration(
            @Valid @RequestBody SaveConfigurationRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        String userId = userDetails.getUserId();
        log.info("Creating configuration '{}' for user '{}'", request.configurationName(), userId);

        AnalyticsConfiguration saved = configurationService.save(toCommand(request, userId, null));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ConfigurationResponse.from(saved));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ConfigurationResponse> updateConfiguration(
            @PathVariable Long id,
            @Valid @RequestBody SaveConfigurationRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        String userId = userDetails.getUserId();
        log.info("Updating configuration '{}' for user '{}'", id, userId);

        AnalyticsConfiguration updated = configurationService.save(toCommand(request, userId, id));
        return ResponseEntity.ok(ConfigurationResponse.from(updated));
    }

    @GetMapping
    public ResponseEntity<List<ConfigurationResponse>> getUserConfigurations(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        String userId = userDetails.getUserId();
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
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        String userId = userDetails.getUserId();
        log.info("Deleting configuration '{}' for user '{}'", id, userId);
        configurationService.delete(id, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/analytics")
    public ResponseEntity<CarModelAnalyticsResponse> getAnalyticsFromConfiguration(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        String userId = userDetails.getUserId();
        UserSubscriptionPlan plan = userDetails.getSubscriptionPlan();


        return configurationService.getById(id)
                .filter(config -> config.getUserId().equals(userId))
                .map(config -> {
                    ModelAnalyticsQuery query = AnalyticsConfigurationMapper.toModelAnalyticsQuery(config);
                    return analyticsQueryService.getModelAnalytics(userId, query, plan);
                })
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private SaveConfigurationCommand toCommand(SaveConfigurationRequest request, String userId, Long id) {
        return SaveConfigurationCommand.builder()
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
    }
}