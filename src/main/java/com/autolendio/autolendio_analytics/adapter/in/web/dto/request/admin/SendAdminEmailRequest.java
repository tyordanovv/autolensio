package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SendAdminEmailRequest(
        @NotBlank(message = "Subject is required")
        @Size(max = 255, message = "Subject must be at most 255 characters")
        String subject,

        @NotBlank(message = "Email body is required")
        @Size(max = 200_000, message = "Email body must be at most 200000 characters")
        String htmlBody,

        List<String> recipientUserIds,

        Boolean sendToAllActive
) {
    public boolean sendToAllActiveOrDefault() {
        return Boolean.TRUE.equals(sendToAllActive);
    }
}
