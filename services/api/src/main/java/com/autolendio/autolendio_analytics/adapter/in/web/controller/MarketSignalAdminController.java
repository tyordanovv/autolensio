package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.govdata.MarketSignalRun;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.MarketSignalAdminUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Admin side of market signals: run history, and computing a run on demand. */
@RestController
@RequestMapping("/api/admin/market-signals")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class MarketSignalAdminController {

    private final MarketSignalAdminUseCase marketSignals;

    @GetMapping("/runs")
    public ResponseEntity<List<MarketSignalRun>> runs(@RequestParam(defaultValue = "24") int limit) {
        return ResponseEntity.ok(marketSignals.history(limit));
    }

    /**
     * Computes signals as of {@code asOf} (default today) and returns every model's row. A dry run by default:
     * that is how the rules are re-checked on a fresh snapshot (pass the snapshot's date). {@code persist=true}
     * adds the run to the track record; 409 if one exists for that date.
     */
    @PostMapping("/compute")
    public ResponseEntity<?> compute(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf,
            @RequestParam(defaultValue = "false") boolean persist,
            @AuthenticationPrincipal CustomUserDetails admin
    ) {
        LocalDate date = asOf == null ? LocalDate.now() : asOf;
        log.info("Admin '{}' computed market signals as of {} (persist={})", admin.getUserId(), date, persist);
        try {
            return ResponseEntity.ok(marketSignals.compute(date, persist, "ADMIN"));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "MARKET_SIGNALS_CONFLICT", "message", e.getMessage()));
        }
    }
}
