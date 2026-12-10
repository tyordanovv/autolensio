package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Builder;

@Builder
public record SaveScrapeEndpointRequest(
        @NotBlank @Pattern(regexp = "^https?://.+", message = "must be an absolute http(s) URL") String url,
        @NotBlank String make,
        @NotBlank String model,
        Boolean active
) {
    public boolean activeOrDefault() {
        return active == null || active;
    }
}
