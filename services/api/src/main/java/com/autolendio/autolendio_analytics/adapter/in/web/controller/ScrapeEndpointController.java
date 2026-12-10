package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin.SaveScrapeEndpointRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.ScrapeEndpointResponse;
import com.autolendio.autolendio_analytics.application.dto.scrapeendpoint.SaveScrapeEndpointCommand;
import com.autolendio.autolendio_analytics.application.dto.scrapeendpoint.ScrapeEndpointView;
import com.autolendio.autolendio_analytics.domain.port.in.admin.ScrapeEndpointUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/scrape-endpoints")
@RequiredArgsConstructor
@Slf4j
public class ScrapeEndpointController {

    private final ScrapeEndpointUseCase scrapeEndpointUseCase;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ScrapeEndpointResponse>> getAll() {
        List<ScrapeEndpointResponse> endpoints = scrapeEndpointUseCase.getAll()
                .stream()
                .map(ScrapeEndpointResponse::from)
                .toList();

        return ResponseEntity.ok(endpoints);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ScrapeEndpointResponse> create(@Valid @RequestBody SaveScrapeEndpointRequest request) {
        log.info("Creating scrape endpoint for {}/{}", request.make(), request.model());

        ScrapeEndpointView created = scrapeEndpointUseCase.create(toCommand(null, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ScrapeEndpointResponse.from(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ScrapeEndpointResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody SaveScrapeEndpointRequest request
    ) {
        log.info("Updating scrape endpoint {}", id);

        ScrapeEndpointView updated = scrapeEndpointUseCase.update(id, toCommand(id, request));
        return ResponseEntity.ok(ScrapeEndpointResponse.from(updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        log.info("Deleting scrape endpoint {}", id);

        scrapeEndpointUseCase.delete(id);
        return ResponseEntity.noContent().build();
    }

    private SaveScrapeEndpointCommand toCommand(Long id, SaveScrapeEndpointRequest request) {
        return SaveScrapeEndpointCommand.builder()
                .id(id)
                .url(request.url())
                .make(request.make())
                .model(request.model())
                .active(request.activeOrDefault())
                .build();
    }
}
