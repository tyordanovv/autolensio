package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.SellValuationRequest;
import com.autolendio.autolendio_analytics.domain.port.in.RequestSellValuationUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Public lead-capture endpoints for the marketing landing page (market-insights-hub).
 * No auth — abuse is bounded by the per-IP rate limit and the per-email send cooldown
 * in ConsumerValuationService.
 */
@RestController
@RequestMapping("/api/public/consumer-reports")
@RequiredArgsConstructor
public class ConsumerReportController {

    private final RequestSellValuationUseCase requestSellValuationUseCase;

    @PostMapping("/sell")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> requestSellReport(@Valid @RequestBody SellValuationRequest request) {
        requestSellValuationUseCase.requestSellValuation(request.toCommand());
        return Map.of("status", "ACCEPTED");
    }
}
