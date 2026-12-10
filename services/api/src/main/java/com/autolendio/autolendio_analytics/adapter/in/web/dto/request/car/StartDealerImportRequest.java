package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.car;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Builder;

@Builder
public record StartDealerImportRequest(
        @NotBlank
        @Pattern(
                regexp = "^https://[a-zA-Z0-9-]+\\.mobile\\.bg/?$",
                message = "Must be a dealer storefront URL like https://<dealer>.mobile.bg"
        )
        String storefrontUrl
) {}
