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
 * carrier's contact. Dealer-only, the mirror image of {@link CarrierTripController}. The trips
 * that fit one of the dealer's loads are under {@link DealerLoadController}.
 */
@RestController
@RequestMapping("/api/transport/trips")
@PreAuthorize("hasRole('DEALER')")
@RequiredArgsConstructor
@Slf4j
public class TransportSearchController {

    private final SearchTripUseCase searchTripUseCase;

    /**
     * Every trip on the board, or only those carrying a car from {@code from} to {@code to}
     * (ISO country codes; either may be left out for any country), departing on {@code after} or
     * later (today when left out or past), soonest first.
     */
    @GetMapping
    public ResponseEntity<List<TripResponse>> search(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate after
    ) {
        log.info("Searching transport trips: from={}, to={}, after={}", from, to, after);

        TripSearchQuery query = new TripSearchQuery(blankToNull(from), blankToNull(to), after);
        return ResponseEntity.ok(searchTripUseCase.searchTrips(query).stream()
                .map(TripResponse::from)
                .toList());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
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
