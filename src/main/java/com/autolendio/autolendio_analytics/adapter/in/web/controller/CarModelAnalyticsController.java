package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.CarModelAnalyticsResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.dashboard.CarGenerationDto;
import com.autolendio.autolendio_analytics.application.dto.model.ModelAnalyticsQuery;
import com.autolendio.autolendio_analytics.application.dto.usage.UsageStatus;
import com.autolendio.autolendio_analytics.application.service.car.CarGenerationService;
import com.autolendio.autolendio_analytics.application.service.analytics.ModelAnalyticsQueryService;
import com.autolendio.autolendio_analytics.application.service.analytics.UsageTrackingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Year;

@RestController
@RequestMapping("/api/cars")
@RequiredArgsConstructor
@Slf4j
public class CarModelAnalyticsController {

    private final CarGenerationService carGenerationService;
    private final ModelAnalyticsQueryService analyticsQueryService;
    private final UsageTrackingService usageTrackingService;

    @GetMapping("/{make}/{model}/{generation}")
    public ResponseEntity<CarModelAnalyticsResponse> getModelAnalytics(
            @PathVariable String make,
            @PathVariable String model,
            @PathVariable String generation,
            @RequestParam(required = false) Integer minPs,
            @RequestParam(required = false) Integer maxPs,
            @RequestParam(required = false) Integer minYear,
            @RequestParam(required = false) Integer maxYear,
            @RequestParam(required = false) Integer minKm,
            @RequestParam(required = false) Integer maxKm,
            @RequestParam(required = false) String fuel,
            @RequestParam(required = false) String gearbox,
            @RequestParam(required = false) Boolean allWheelDrive,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        String userId = userDetails.getUserId();
        log.info("Fetching details for {} {} - {} by user {} (Plan: {})",
                make, model, generation, userId, userDetails.getPlanType());

        CarGenerationDto generationDto = carGenerationService.validateCombination(make, model, generation);

        int effectiveMinYear = minYear != null ? minYear : generationDto.startYear();
        int effectiveMaxYear = maxYear != null ? maxYear :
                (generationDto.endYear() != null ? generationDto.endYear() : Year.now().getValue());

        ModelAnalyticsQuery query = new ModelAnalyticsQuery(
                make, model, generation,
                minPs, maxPs,
                effectiveMinYear, effectiveMaxYear,
                minKm, maxKm,
                fuel, gearbox, allWheelDrive
        );

        CarModelAnalyticsResponse response = analyticsQueryService.getModelAnalytics(
                userId,
                query,
                userDetails.getSubscriptionPlan()
        );

        return ResponseEntity.ok(response);
    }

    @GetMapping("/usage-status")
    public ResponseEntity<UsageStatus> getUsageStatus(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        UsageStatus status = usageTrackingService.checkUsageStatus(
                userDetails.getUserId(),
                userDetails.getSubscriptionPlan()
        );
        return ResponseEntity.ok(status);
    }
}