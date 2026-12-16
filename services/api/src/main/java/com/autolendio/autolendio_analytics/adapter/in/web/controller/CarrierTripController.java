package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.transport.SaveTripRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.transport.UpdateFreeSpotsRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.transport.UpdateTripActiveRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport.TripResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.transport.SaveTripCommand;
import com.autolendio.autolendio_analytics.domain.port.in.transport.ManageTripUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * A carrier's own trips — "Моите курсове". Carrier-only: a dealer account gets 403 here the
 * same way a carrier gets 403 on dealer-only endpoints (see CustomUserDetailsService's
 * ROLE_DEALER/ROLE_CARRIER authority).
 */
@RestController
@RequestMapping("/api/carrier/trips")
@PreAuthorize("hasRole('CARRIER')")
@RequiredArgsConstructor
@Slf4j
public class CarrierTripController {

    private final ManageTripUseCase manageTripUseCase;

    @GetMapping
    public ResponseEntity<List<TripResponse>> listMyTrips(@AuthenticationPrincipal CustomUserDetails principal) {
        log.info("Carrier '{}' listing their trips", principal.getUserId());

        return ResponseEntity.ok(manageTripUseCase.listMyTrips(principal.getUserId()).stream()
                .map(TripResponse::from)
                .toList());
    }

    @PostMapping
    public ResponseEntity<TripResponse> createTrip(
            @Valid @RequestBody SaveTripRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        log.info("Carrier '{}' creating a trip", principal.getUserId());

        TripResponse created = TripResponse.from(
                manageTripUseCase.createTrip(toCommand(principal.getUserId(), request)));

        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<TripResponse> updateTrip(
            @PathVariable Long id,
            @Valid @RequestBody SaveTripRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        log.info("Carrier '{}' updating trip {}", principal.getUserId(), id);

        return ResponseEntity.ok(TripResponse.from(
                manageTripUseCase.updateTrip(id, toCommand(principal.getUserId(), request))));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTrip(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        log.info("Carrier '{}' deleting trip {}", principal.getUserId(), id);

        manageTripUseCase.deleteTrip(id, principal.getUserId());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/free-spots")
    public ResponseEntity<TripResponse> updateFreeSpots(
            @PathVariable Long id,
            @Valid @RequestBody UpdateFreeSpotsRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        log.info("Carrier '{}' setting trip {} free spots to {}", principal.getUserId(), id, request.freeSpots());

        return ResponseEntity.ok(TripResponse.from(
                manageTripUseCase.updateFreeSpots(id, principal.getUserId(), request.freeSpots())));
    }

    @PatchMapping("/{id}/active")
    public ResponseEntity<TripResponse> setActive(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTripActiveRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        log.info("Carrier '{}' setting trip {} active={}", principal.getUserId(), id, request.active());

        return ResponseEntity.ok(TripResponse.from(
                manageTripUseCase.setActive(id, principal.getUserId(), request.active())));
    }

    private SaveTripCommand toCommand(String carrierId, SaveTripRequest request) {
        return new SaveTripCommand(
                carrierId,
                request.stops().stream()
                        .map(s -> new SaveTripCommand.TripStopInput(s.countryCode(), s.city()))
                        .toList(),
                request.departureDate(),
                request.freeSpots(),
                request.capacity(),
                request.pricePerCar()
        );
    }
}
