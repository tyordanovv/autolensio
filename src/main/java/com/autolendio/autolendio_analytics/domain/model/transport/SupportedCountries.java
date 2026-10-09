package com.autolendio.autolendio_analytics.domain.model.transport;

import java.util.Set;

/**
 * ISO-3166-1 alpha-2 codes the transport feature accepts for a trip stop. EU-wide per the
 * product scope (dealers import cars from across the EU), plus the EEA/EFTA countries and the
 * UK that BG carriers commonly run to/from, plus the Western Balkans the landing page already
 * targets ({@code areaServed} in market-insights-hub/index.html).
 */
public final class SupportedCountries {

    public static final Set<String> CODES = Set.of(
            // EU-27
            "AT", "BE", "BG", "HR", "CY", "CZ", "DK", "EE", "FI", "FR", "DE", "GR", "HU", "IE",
            "IT", "LV", "LT", "LU", "MT", "NL", "PL", "PT", "RO", "SK", "SI", "ES", "SE",
            // EEA/EFTA + UK
            "NO", "CH", "IS", "LI", "GB",
            // Western Balkans
            "RS", "MK", "BA", "ME", "AL"
    );

    public static boolean isSupported(String code) {
        return code != null && CODES.contains(code.toUpperCase());
    }

    private SupportedCountries() {}
}
