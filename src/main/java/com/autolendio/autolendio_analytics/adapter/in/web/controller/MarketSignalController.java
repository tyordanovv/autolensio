package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.application.dto.govdata.MarketDepthView;
import com.autolendio.autolendio_analytics.application.dto.govdata.MarketSignalsView;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.MarketSignalsUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * "Пазарни сигнали" for dealers: the latest run's signals and the supply cover of every model.
 *
 * <p>No {@code trackQuery()}: like the registrations view, this is market context rather than a model query, and
 * metering it would blur the per-model demand signal.
 */
@RestController
@RequestMapping("/api/market/signals")
@RequiredArgsConstructor
public class MarketSignalController {

    private final MarketSignalsUseCase signals;

    @GetMapping
    public ResponseEntity<MarketSignalsView> signals() {
        return ResponseEntity.ok(signals.signals());
    }

    @GetMapping("/depth")
    public ResponseEntity<MarketDepthView> depth() {
        return ResponseEntity.ok(signals.depth());
    }
}
