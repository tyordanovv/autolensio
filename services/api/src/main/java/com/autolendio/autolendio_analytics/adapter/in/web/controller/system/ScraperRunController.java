package com.autolendio.autolendio_analytics.adapter.in.web.controller.system;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.system.StartScrapeRunRequest;
import com.autolendio.autolendio_analytics.application.dto.scraper.ScrapeRunStarted;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunState;
import com.autolendio.autolendio_analytics.application.service.system.ScraperRunService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Manual scrape runs, on top of the nightly schedule.
 *
 * <p>Starting one returns 202 immediately — the scrape runs in the scraper's background for up to
 * ~2 hours and is <em>not</em> awaited here. Poll {@code GET /run} for progress, or read the same
 * state off the {@code /topic/system-state} websocket push, which carries it every 5s.
 *
 * <p>Runs are globally exclusive and share one lock with the nightly run, so a start can come back
 * 409 — that means "retry later", and the caller should not retry in a tight loop.
 */
@RestController
@RequestMapping("/api/admin/scraper")
@RequiredArgsConstructor
@Slf4j
public class ScraperRunController {

    private final ScraperRunService scraperRunService;

    @PostMapping("/run")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ScrapeRunStarted> start(
            @RequestBody(required = false) StartScrapeRunRequest request
    ) {
        StartScrapeRunRequest selection = request != null ? request : StartScrapeRunRequest.empty();

        log.info("Manual scrape run requested: make={}, model={}, makes={}",
                selection.make(), selection.model(), selection.makes());

        ScrapeRunStarted started = scraperRunService.start(selection.toCommand());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(started);
    }

    @GetMapping("/run")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ScraperRunState> current() {
        return ResponseEntity.ok(scraperRunService.currentRun());
    }
}
