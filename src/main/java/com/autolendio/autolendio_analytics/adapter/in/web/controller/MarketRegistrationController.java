package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.application.dto.govdata.MarketOverviewView;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelRegistrationsView;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.MarketRegistrationsUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Official first registrations (МВР open data) for dealers: per car model and nationally.
 *
 * <p>No {@code trackQuery()}: like the garage benchmark, these are context around a model the dealer is
 * already looking at, and metering them would blur the per-model demand signal.
 */
@RestController
@RequestMapping("/api/market/registrations")
@RequiredArgsConstructor
public class MarketRegistrationController {

    private final MarketRegistrationsUseCase registrations;

    @GetMapping("/models")
    public ResponseEntity<ModelRegistrationsView> forModel(
            @RequestParam String make,
            @RequestParam String model,
            @RequestParam(defaultValue = "24") int months
    ) {
        return ResponseEntity.ok(registrations.forModel(make, model, months));
    }

    @GetMapping("/overview")
    public ResponseEntity<MarketOverviewView> overview(@RequestParam(defaultValue = "24") int months) {
        return ResponseEntity.ok(registrations.overview(months));
    }
}
