package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth;

import com.autolendio.autolendio_analytics.application.dto.profile.EmailPreferencesView;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;

import java.time.Instant;

@Builder
public record EmailPreferencesResponse(
        String email,
        boolean marketingConsent,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant marketingConsentUpdatedAt,
        boolean serviceNotifications,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant serviceNotificationsUpdatedAt
) {
    public static EmailPreferencesResponse from(EmailPreferencesView view) {
        return EmailPreferencesResponse.builder()
                .email(view.email())
                .marketingConsent(view.marketingConsent())
                .marketingConsentUpdatedAt(view.marketingConsentUpdatedAt())
                .serviceNotifications(view.serviceNotifications())
                .serviceNotificationsUpdatedAt(view.serviceNotificationsUpdatedAt())
                .build();
    }
}
