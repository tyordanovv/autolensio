package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A draft to preview in the admin's own inbox — same limits as a real send. */
public record SendTestEmailRequest(
        @NotBlank(message = "Subject is required")
        @Size(max = 255, message = "Subject must be at most 255 characters")
        String subject,

        @NotBlank(message = "Email body is required")
        @Size(max = 200_000, message = "Email body must be at most 200000 characters")
        String htmlBody
) {
}
