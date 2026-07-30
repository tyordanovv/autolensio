package com.autolendio.autolendio_analytics.domain.port.in.auth;

import com.autolendio.autolendio_analytics.application.dto.profile.EmailPreferencesView;

/** Reading/updating marketing-email consent, both for a logged-in dealer and via the public unsubscribe-token link. */
public interface ManageEmailPreferencesUseCase {
    EmailPreferencesView getByUserId(String userId);

    EmailPreferencesView updateByUserId(String userId, boolean marketingConsent);

    EmailPreferencesView getByToken(String unsubscribeToken);

    EmailPreferencesView updateByToken(String unsubscribeToken, boolean marketingConsent);
}
