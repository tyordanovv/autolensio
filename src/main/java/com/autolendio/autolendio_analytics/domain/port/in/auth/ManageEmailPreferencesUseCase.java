package com.autolendio.autolendio_analytics.domain.port.in.auth;

import com.autolendio.autolendio_analytics.application.dto.profile.EmailPreferencesView;

/**
 * Reading/updating email consent — marketing campaigns and product notifications, independently —
 * both for a logged-in dealer and via the public unsubscribe-token link.
 * A null switch in an update means "leave unchanged".
 */
public interface ManageEmailPreferencesUseCase {
    EmailPreferencesView getByUserId(String userId);

    EmailPreferencesView updateByUserId(String userId, Boolean marketingConsent, Boolean serviceNotifications);

    EmailPreferencesView getByToken(String unsubscribeToken);

    EmailPreferencesView updateByToken(String unsubscribeToken, Boolean marketingConsent, Boolean serviceNotifications);

    /** One-click unsubscribe from a single list ({@code marketing} or {@code service}). */
    EmailPreferencesView unsubscribe(String unsubscribeToken, String list);
}
