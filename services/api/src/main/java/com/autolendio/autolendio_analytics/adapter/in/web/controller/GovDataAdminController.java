package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.govdata.GovAliasRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.govdata.ConfirmAliasCommand;
import com.autolendio.autolendio_analytics.application.dto.govdata.GovCoverageView;
import com.autolendio.autolendio_analytics.application.dto.govdata.GovIngestStatusView;
import com.autolendio.autolendio_analytics.application.dto.govdata.RawModelVolume;
import com.autolendio.autolendio_analytics.domain.model.govdata.AliasStatus;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.GovDataIngestUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.GovModelAliasAdminUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/**
 * Admin side of the government data integration: ingest runs, catalog coverage, and review of the
 * МВР-make/model → catalog mapping.
 */
@RestController
@RequestMapping("/api/admin/govdata")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class GovDataAdminController {

    private final GovDataIngestUseCase ingest;
    private final GovModelAliasAdminUseCase aliases;

    @GetMapping("/status")
    public ResponseEntity<GovIngestStatusView> status() {
        return ResponseEntity.ok(ingest.status());
    }

    /** Ingests whatever is newer than the latest ingested snapshot. Synchronous: normally one snapshot. */
    @PostMapping("/ingest")
    public ResponseEntity<GovIngestStatusView> ingestNew(@AuthenticationPrincipal CustomUserDetails admin) {
        log.info("Admin '{}' triggered a gov data ingest", admin.getUserId());
        return ResponseEntity.ok(ingest.ingestNew("ADMIN"));
    }

    /**
     * Loads history from {@code from} (yyyy-MM) in the background; poll {@code GET /status}. МВР's
     * make/model tables start in August 2020. 409 while another run is in progress.
     */
    @PostMapping("/backfill")
    public ResponseEntity<?> backfill(
            @RequestParam(defaultValue = "2020-08") @DateTimeFormat(pattern = "yyyy-MM") YearMonth from,
            @AuthenticationPrincipal CustomUserDetails admin
    ) {
        log.info("Admin '{}' started a gov data backfill from {}", admin.getUserId(), from);
        try {
            return ResponseEntity.accepted().body(ingest.startBackfill(from));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "GOV_INGEST_RUNNING", "message", e.getMessage()));
        }
    }

    @PostMapping("/eurostat/refresh")
    public ResponseEntity<Void> refreshEurostat() {
        ingest.refreshEurostat();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/coverage")
    public ResponseEntity<GovCoverageView> coverage(@RequestParam(defaultValue = "12") int months) {
        return ResponseEntity.ok(aliases.coverage(months));
    }

    @GetMapping("/aliases")
    public ResponseEntity<List<RawModelVolume>> listAliases(
            @RequestParam(required = false) AliasStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return ResponseEntity.ok(aliases.listAliases(status, q, page, size));
    }

    @PutMapping("/aliases")
    public ResponseEntity<Void> confirm(@Valid @RequestBody GovAliasRequest request,
                                        @AuthenticationPrincipal CustomUserDetails admin) {
        aliases.confirm(new ConfirmAliasCommand(request.makeRaw(), request.modelRaw(), request.make(), request.model(),
                admin.getUserId()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/aliases/reject")
    public ResponseEntity<Void> reject(@Valid @RequestBody GovAliasRequest request,
                                       @AuthenticationPrincipal CustomUserDetails admin) {
        aliases.reject(request.makeRaw(), request.modelRaw(), admin.getUserId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/aliases/resuggest")
    public ResponseEntity<Map<String, Integer>> resuggest() {
        return ResponseEntity.ok(Map.of("changed", aliases.resuggest()));
    }
}
