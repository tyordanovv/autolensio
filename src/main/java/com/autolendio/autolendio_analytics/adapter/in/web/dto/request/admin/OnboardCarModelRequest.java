package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;

import java.util.List;

@Builder
public record OnboardCarModelRequest(
        @NotBlank @Pattern(regexp = "^https?://.+", message = "must be an absolute http(s) URL") String url,
        @NotBlank String make,
        @NotBlank String model,
        @NotEmpty(message = "at least one generation is required") @Valid List<GenerationRequest> generations
) {
    @Builder
    public record GenerationRequest(
            @NotBlank String generationName,
            @NotNull Integer startYear,
            Integer endYear,
            @Pattern(regexp = "^https?://.+", message = "must be an absolute http(s) URL")
            @Size(max = 1024) String imageUrl
    ) {}
}
