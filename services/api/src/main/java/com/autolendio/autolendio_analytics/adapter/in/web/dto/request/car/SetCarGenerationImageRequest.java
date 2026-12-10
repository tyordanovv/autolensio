package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.car;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;

/**
 * imageUrl is nullable on purpose: null (or blank) clears the image, e.g. to drop a dead link.
 */
@Builder
public record SetCarGenerationImageRequest(
        @NotBlank String make,
        @NotBlank String model,
        @NotBlank String generationName,
        @Pattern(regexp = "^https?://.+", message = "must be an absolute http(s) URL")
        @Size(max = 1024) String imageUrl
) {}
