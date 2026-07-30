package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth.UpdateEmailPreferencesRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth.EmailPreferencesResponse;
import com.autolendio.autolendio_analytics.domain.port.in.auth.ManageEmailPreferencesUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public, token-based email-preferences page reached from the unsubscribe link in admin
 * campaign emails (AdminEmailDispatcher). Unlike the tracking pixel, an unknown token here
 * surfaces as a 404 (via NotFoundException) — the visitor needs to know the link is bad,
 * it isn't a passive beacon.
 */
@RestController
@RequestMapping("/api/public/email-preferences")
@RequiredArgsConstructor
@Slf4j
public class EmailPreferencesController {

    private final ManageEmailPreferencesUseCase emailPreferencesUseCase;

    @GetMapping
    public EmailPreferencesResponse getPreferences(@RequestParam String token) {
        return EmailPreferencesResponse.from(emailPreferencesUseCase.getByToken(token));
    }

    @PatchMapping
    public EmailPreferencesResponse updatePreferences(
            @RequestParam String token,
            @Valid @RequestBody UpdateEmailPreferencesRequest request
    ) {
        log.info("Email preferences updated via public link: marketingConsent={}", request.marketingConsent());
        return EmailPreferencesResponse.from(
                emailPreferencesUseCase.updateByToken(token, request.marketingConsent()));
    }
}
