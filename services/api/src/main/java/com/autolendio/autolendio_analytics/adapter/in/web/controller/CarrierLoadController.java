package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport.LoadContactResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport.LoadResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.domain.port.in.transport.FindLoadsUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Loads for carriers ("Заявки"). By default only the open loads that fit one of the carrier's
 * upcoming trips with free spots; {@code ?scope=all} lists every open load, each with the trips it
 * fits (none for a load off the carrier's routes). Carrier-only, the mirror image of
 * {@link TransportSearchController}.
 */
@RestController
@RequestMapping("/api/carrier/loads")
@PreAuthorize("hasRole('CARRIER')")
@RequiredArgsConstructor
@Slf4j
public class CarrierLoadController {

    private final FindLoadsUseCase findLoadsUseCase;

    @GetMapping
    public ResponseEntity<List<LoadResponse>> listLoads(
            @RequestParam(defaultValue = "routes") String scope,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        boolean all = switch (scope) {
            case "routes" -> false;
            case "all" -> true;
            default -> throw new IllegalArgumentException("scope must be 'routes' or 'all'");
        };
        log.info("Carrier '{}' listing loads ({})", principal.getUserId(), scope);

        String carrierId = principal.getUserId();
        return ResponseEntity.ok((all ? findLoadsUseCase.allOpenLoads(carrierId) : findLoadsUseCase.loadsOnMyRoutes(carrierId))
                .stream()
                .map(LoadResponse::from)
                .toList());
    }

    @PostMapping("/{id}/contact")
    public ResponseEntity<LoadContactResponse> revealContact(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        log.info("Carrier '{}' revealing contact for load {}", principal.getUserId(), id);

        return ResponseEntity.ok(LoadContactResponse.from(findLoadsUseCase.revealContact(id, principal.getUserId())));
    }
}
