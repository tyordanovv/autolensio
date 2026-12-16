package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.transport.UpdateCarrierProfileRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport.CarrierProfileResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.transport.UpdateCarrierProfileCommand;
import com.autolendio.autolendio_analytics.domain.port.in.transport.UpdateCarrierProfileUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The carrier's company details (the carrier app's profile screen). Reading them needs no
 * endpoint of its own: {@code GET /api/users/me} already returns the company fields.
 */
@RestController
@RequestMapping("/api/carrier/profile")
@PreAuthorize("hasRole('CARRIER')")
@RequiredArgsConstructor
@Slf4j
public class CarrierProfileController {

    private final UpdateCarrierProfileUseCase updateCarrierProfileUseCase;

    @PutMapping
    public ResponseEntity<CarrierProfileResponse> update(
            @Valid @RequestBody UpdateCarrierProfileRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        log.info("Carrier '{}' updating company details", principal.getUserId());

        return ResponseEntity.ok(CarrierProfileResponse.from(updateCarrierProfileUseCase.updateProfile(
                new UpdateCarrierProfileCommand(principal.getUserId(), request.companyName(), request.companyCity(),
                        request.companyEik(), request.phone()))));
    }
}
