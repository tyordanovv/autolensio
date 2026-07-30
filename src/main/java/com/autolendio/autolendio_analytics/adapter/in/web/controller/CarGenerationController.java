package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.car.SetCarGenerationActiveRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.car.SetCarGenerationImageRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car.CarGenerationResponse;
import com.autolendio.autolendio_analytics.application.dto.dashboard.CarGenerationDto;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.port.in.car.FetchCarGenerationsUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.car.SetCarGenerationActiveUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.car.SetCarGenerationImageUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/car-generations")
@RequiredArgsConstructor
public class CarGenerationController {

    private final FetchCarGenerationsUseCase useCase;
    private final SetCarGenerationActiveUseCase setActiveUseCase;
    private final SetCarGenerationImageUseCase setImageUseCase;

    /**
     * Public catalog. Anonymous/normal users get only active generations; admins (valid JWT
     * with ROLE_ADMIN) also get deactivated ones so they can manage them.
     */
    @GetMapping
    public Map<String, Map<String, List<CarGenerationDto>>> getAll(Authentication authentication) {
        return useCase.fetchAll(isAdmin(authentication));
    }

    @PatchMapping("/active")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CarGenerationResponse> setActive(@Valid @RequestBody SetCarGenerationActiveRequest request) {
        CarGeneration updated = setActiveUseCase.setActive(
                request.make(), request.model(), request.generationName(), request.active());
        return ResponseEntity.ok(CarGenerationResponse.from(updated));
    }

    @PatchMapping("/image")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CarGenerationResponse> setImage(@Valid @RequestBody SetCarGenerationImageRequest request) {
        CarGeneration updated = setImageUseCase.setImageUrl(
                request.make(), request.model(), request.generationName(), request.imageUrl());
        return ResponseEntity.ok(CarGenerationResponse.from(updated));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && authentication.getAuthorities().stream()
                        .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
