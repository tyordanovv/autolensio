package com.autolendio.autolendio_analytics.application.dto.bestseller;

import lombok.Builder;

import java.util.List;

@Builder
public record SendCampaignCommand(
        List<String> recipientUserIds,
        boolean sendToAllActive,
        String sentByUserId
) {
}
