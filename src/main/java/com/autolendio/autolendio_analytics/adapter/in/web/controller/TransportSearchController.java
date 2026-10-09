package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport.TripContactResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport.TripResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.transport.TripSearchQuery;
import com.autolendio.autolendio_analytics.domain.port.in.transport.SearchTripUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * The dealer-facing side of transport: searching carrier trips by route and revealing a
 * carrier's contact. Dealer-only, the mirror image of {@link CarrierTripController}.
 */
@RestController
@RequestMapping("/api/transport/trips")
@PreAuthorize("hasRole('DEALER')")
@RequiredArgsConstructor
@Slf4j
public class TransportSearchController {

    private final SearchTripUseCase searchTripUseCase;

    @GetMapping
    public ResponseEntity<List<TripResponse>> search(
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate after
    ) {
        log.info("Searching transport trips: from={}, to={}, after={}", from, to, after);

        return ResponseEntity.ok(searchTripUseCase.searchTrips(new TripSearchQuery(from, to, after)).stream()
                .map(TripResponse::from)
                .toList());
    }

    @PostMapping("/{id}/contact")
    public ResponseEntity<TripContactResponse> revealContact(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        log.info("Dealer '{}' revealing contact for trip {}", principal.getUserId(), id);

        return ResponseEntity.ok(TripContactResponse.from(
                searchTripUseCase.revealContact(id, principal.getUserId())));
    }
}
