package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.domain.port.in.admin.TrackEmailOpenUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Base64;

/**
 * Public (unauthenticated) tracking-pixel endpoint fetched by email clients.
 * Always returns a 1x1 transparent PNG, regardless of token validity.
 */
@RestController
@RequestMapping("/api/public/email-tracking")
@RequiredArgsConstructor
@Slf4j
public class EmailTrackingController {

    private static final byte[] TRANSPARENT_PIXEL = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");

    private final TrackEmailOpenUseCase trackEmailOpenUseCase;

    @GetMapping(value = "/{token}", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> trackOpen(@PathVariable String token) {
        try {
            trackEmailOpenUseCase.trackOpen(token);
        } catch (Exception e) {
            // Never propagate — a 500 to a mail client's image fetch helps no one.
            log.warn("Email open tracking failed for token {}", token, e);
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().mustRevalidate())
                .header("Pragma", "no-cache")
                .body(TRANSPARENT_PIXEL);
    }
}
