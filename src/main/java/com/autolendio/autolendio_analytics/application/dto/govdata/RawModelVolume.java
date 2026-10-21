package com.autolendio.autolendio_analytics.application.dto.govdata;

import com.autolendio.autolendio_analytics.domain.model.govdata.AliasStatus;

/**
 * One raw МВР make/model string with its new+used first registrations over a window and its alias,
 * if any ({@code status} null when no alias row exists yet).
 */
public record RawModelVolume(
        String makeRaw,
        String modelRaw,
        long registrations,
        AliasStatus status,
        String make,
        String model,
        String method,
        double confidence
) {
}
