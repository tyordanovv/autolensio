package com.autolendio.autolendio_analytics.infrastructure.app;

import com.autolendio.autolendio_analytics.domain.model.auth.User;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param frontendUrl        the dealer app, where dealers' emailed links (and every
 *                           account-independent link, such as email preferences) open
 * @param carrierFrontendUrl the carrier app (apps/carrier, tovar.autolensio.com); a carrier's
 *                           verify and reset-password links must open there, because the dealer
 *                           app would sign them into the wrong product
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(String frontendUrl, String apiBaseUrl, String legalTermsVersion, String carrierFrontendUrl) {

    /** The app this account type signs into. Falls back to the dealer app when no carrier app is configured. */
    public String frontendUrlFor(User.AccountType accountType) {
        if (accountType == User.AccountType.CARRIER && carrierFrontendUrl != null && !carrierFrontendUrl.isBlank()) {
            return carrierFrontendUrl;
        }
        return frontendUrl;
    }

    public String frontendUrlFor(User user) {
        return frontendUrlFor(user.getAccountType());
    }
}
