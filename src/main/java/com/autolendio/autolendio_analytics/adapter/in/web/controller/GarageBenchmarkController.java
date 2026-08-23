package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car.GarageBenchmarkResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.domain.port.in.car.GarageBenchmarkUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * The dealer's whole garage measured against the market, in one call.
 *
 * <p>Kept apart from {@code /api/dealer/imports} and {@code /api/dealer/cars} because it spans
 * both: the dealer sees one inventory, and a verdict does not care which table a car was
 * entered through. Rows are keyed by {@code (source, itemId)} so the client can join them onto
 * whichever list it already has loaded.
 *
 * <p>One batch endpoint rather than a per-card lookup: the comparable queries behind it are
 * cached per filter, so resolving a garage together is dramatically cheaper than resolving it
 * a card at a time, and the client gets a single loading state.
 */
@RestController
@RequestMapping("/api/dealer/garage")
@RequiredArgsConstructor
@Slf4j
public class GarageBenchmarkController {

    private final GarageBenchmarkUseCase benchmarkUseCase;

    @GetMapping("/benchmarks")
    public ResponseEntity<List<GarageBenchmarkResponse>> benchmarks(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        String userId = userDetails.getUserId();
        log.info("Benchmarking garage for dealer '{}'", userId);

        List<GarageBenchmarkResponse> response = benchmarkUseCase.benchmarkGarage(userId).stream()
                .map(GarageBenchmarkResponse::from)
                .toList();

        return ResponseEntity.ok(response);
    }
}
