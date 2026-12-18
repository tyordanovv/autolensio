package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.transport.SaveLoadRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport.LoadResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport.TripResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.transport.SaveLoadCommand;
import com.autolendio.autolendio_analytics.domain.port.in.transport.ManageLoadUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.transport.SearchTripUseCase;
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
 * A dealer's own loads ("Товари"): cars to move, posted for every carrier, those whose trips pass
 * by first, and the carriers' trips that fit each one.
 * Dealer-only, like the rest of {@code /api/transport}; carriers see loads through
 * {@link CarrierLoadController}.
 */
@RestController
@RequestMapping("/api/transport/loads")
@PreAuthorize("hasRole('DEALER')")
@RequiredArgsConstructor
@Slf4j
public class DealerLoadController {

    private final ManageLoadUseCase manageLoadUseCase;
    private final SearchTripUseCase searchTripUseCase;

    @GetMapping
    public ResponseEntity<List<LoadResponse>> listMyLoads(@AuthenticationPrincipal CustomUserDetails principal) {
        log.info("Dealer '{}' listing their loads", principal.getUserId());

        return ResponseEntity.ok(manageLoadUseCase.listMyLoads(principal.getUserId()).stream()
                .map(LoadResponse::from)
                .toList());
    }

    @PostMapping
    public ResponseEntity<LoadResponse> createLoad(
            @Valid @RequestBody SaveLoadRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        log.info("Dealer '{}' posting a load", principal.getUserId());

        return ResponseEntity.status(HttpStatus.CREATED).body(LoadResponse.from(
                manageLoadUseCase.createLoad(toCommand(principal.getUserId(), request))));
    }

    @PutMapping("/{id}")
    public ResponseEntity<LoadResponse> updateLoad(
            @PathVariable Long id,
            @Valid @RequestBody SaveLoadRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        log.info("Dealer '{}' updating load {}", principal.getUserId(), id);

        return ResponseEntity.ok(LoadResponse.from(
                manageLoadUseCase.updateLoad(id, toCommand(principal.getUserId(), request))));
    }

    /**
     * The carriers' trips that can carry this load, soonest first: the same rule that puts the load
     * on those carriers' Заявки ({@code TransportLoad.fittingTrips}). Empty once it is closed or its
     * days are over; another dealer's load is a 404.
     */
    @GetMapping("/{id}/trips")
    public ResponseEntity<List<TripResponse>> tripsForLoad(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        log.info("Dealer '{}' listing the trips that fit load {}", principal.getUserId(), id);

        return ResponseEntity.ok(searchTripUseCase.tripsForLoad(id, principal.getUserId()).stream()
                .map(TripResponse::from)
                .toList());
    }

    /** "Намерих превоз": hides the load from carriers and keeps it in the dealer's list. */
    @PostMapping("/{id}/close")
    public ResponseEntity<LoadResponse> closeLoad(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        log.info("Dealer '{}' closing load {}", principal.getUserId(), id);

        return ResponseEntity.ok(LoadResponse.from(manageLoadUseCase.closeLoad(id, principal.getUserId())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteLoad(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
        log.info("Dealer '{}' deleting load {}", principal.getUserId(), id);

        manageLoadUseCase.deleteLoad(id, principal.getUserId());
        return ResponseEntity.noContent().build();
    }

    private SaveLoadCommand toCommand(String dealerId, SaveLoadRequest r) {
        List<SaveLoadCommand.CarInput> cars = r.cars().stream()
                .map(car -> new SaveLoadCommand.CarInput(car.description(), car.year(), car.count(), car.drivable()))
                .toList();
        return new SaveLoadCommand(dealerId, r.fromCountry(), r.fromCity(), r.toCountry(), r.toCity(),
                r.pickupFrom(), r.pickupTo(), cars, r.pricePerCar());
    }
}
