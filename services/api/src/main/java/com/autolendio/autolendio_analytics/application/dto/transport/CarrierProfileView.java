package com.autolendio.autolendio_analytics.application.dto.transport;

/**
 * The company details a dealer sees on a carrier's trips, after an edit.
 *
 * @param verificationReset true when this edit removed the "Проверена фирма" label (a new
 *                          company name or ЕИК), so the app can say why it disappeared
 */
public record CarrierProfileView(
        String companyName,
        String companyCity,
        String companyEik,
        String phone,
        boolean carrierVerified,
        boolean verificationReset
) {
}
