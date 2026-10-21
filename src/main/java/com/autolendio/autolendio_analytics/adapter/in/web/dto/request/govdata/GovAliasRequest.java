package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.govdata;

import jakarta.validation.constraints.NotBlank;

/**
 * A raw МВР make/model string, plus the catalog make/model to map it to when confirming.
 * {@code make}/{@code model} are ignored on reject.
 */
public record GovAliasRequest(
        @NotBlank String makeRaw,
        @NotBlank String modelRaw,
        String make,
        String model
) {
}
