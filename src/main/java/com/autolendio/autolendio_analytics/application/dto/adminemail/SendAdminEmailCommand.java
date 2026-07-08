package com.autolendio.autolendio_analytics.application.dto.adminemail;

import lombok.Builder;

import java.util.List;

@Builder
public record SendAdminEmailCommand(
        String subject,
        String htmlBody,
        List<String> recipientUserIds,
        boolean sendToAllActive,
        String sentByUserId
) {
}
