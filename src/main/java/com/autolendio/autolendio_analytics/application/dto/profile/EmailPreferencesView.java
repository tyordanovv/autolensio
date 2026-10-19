package com.autolendio.autolendio_analytics.application.dto.profile;

import java.time.Instant;

public record EmailPreferencesView(
        String email,
        boolean marketingConsent,
        Instant marketingConsentUpdatedAt,
        boolean serviceNotifications,
        Instant serviceNotificationsUpdatedAt
) {}
