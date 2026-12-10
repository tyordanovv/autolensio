package com.autolendio.autolendio_analytics.application.dto.adminemail;

import lombok.Builder;

import java.util.List;

/**
 * @param dealersOnly with {@code sendToAllActive}, skip carrier accounts — for campaigns about
 *                    the car market, which a transport company has no use for
 */
@Builder
public record SendAdminEmailCommand(
        String subject,
        String htmlBody,
        List<String> recipientUserIds,
        boolean sendToAllActive,
        boolean dealersOnly,
        String sentByUserId
) {
}
