package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.consumer;

import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerValuationCommand;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The landing page's valuation form. Unknown fields are ignored on purpose: forms deployed before
 * V51 still send a {@code phone}, which is no longer kept.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ConsumerValuationRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        @Size(max = 255)
        String email,

        @NotBlank(message = "Make is required")
        @Size(max = 100)
        String make,

        @NotBlank(message = "Model is required")
        @Size(max = 100)
        String model,

        @NotBlank(message = "Generation is required")
        @Size(max = 100)
        String generation,

        @Size(max = 50)
        String fuel,

        Boolean allWheelDrive,

        @NotNull(message = "Year is required")
        @Min(1950) @Max(2100)
        Integer year,

        @Min(0) @Max(2_000_000)
        Integer km,

        @Min(0) @Max(9999)
        Integer ps
) {
    public ConsumerValuationCommand toCommand() {
        return new ConsumerValuationCommand(
                email.trim().toLowerCase(),
                make.trim(),
                model.trim(),
                generation.trim(),
                fuel != null && !fuel.isBlank() ? fuel.trim() : null,
                allWheelDrive,
                year,
                km,
                ps);
    }
}
