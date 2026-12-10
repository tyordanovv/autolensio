package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth.UpdateEmailPreferencesRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth.EmailPreferencesResponse;
import com.autolendio.autolendio_analytics.domain.port.in.auth.ManageEmailPreferencesUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public, token-based email-preferences page reached from the footer of every campaign and
 * product-notification email, plus the RFC 8058 one-click endpoint mail clients call from the
 * {@code List-Unsubscribe} header. Unlike the tracking pixel, an unknown token here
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
        return EmailPreferencesResponse.from(emailPreferencesUseCase.updateByToken(
                token, request.marketingConsent(), request.serviceNotifications()));
    }

    /**
     * One-click unsubscribe (RFC 8058). Mail clients POST here with the body
     * {@code List-Unsubscribe=One-Click} and no session, so it must act on the token alone and
     * never require a page. POST-only: link scanners prefetch GETs, and a GET that unsubscribes
     * would opt people out the moment their mail server scanned the message.
     */
    @PostMapping("/unsubscribe")
    public EmailPreferencesResponse oneClickUnsubscribe(@RequestParam String token, @RequestParam String list) {
        log.info("One-click unsubscribe: list={}", list);
        return EmailPreferencesResponse.from(emailPreferencesUseCase.unsubscribe(token, list));
    }
}
