package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin;

import com.autolendio.autolendio_analytics.domain.model.admin.BestSellerCampaign;
import com.autolendio.autolendio_analytics.domain.model.admin.CampaignKind;
import com.autolendio.autolendio_analytics.domain.model.admin.CampaignStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;

import java.time.Instant;

@Builder
public record BestSellerCampaignResponse(
        String id,
        CampaignKind kind,
        String period,
        String subject,
        String htmlBody,
        CampaignStatus status,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant generatedAt,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant updatedAt,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant sentAt,
        String sentAdminEmailId
) {
    public static BestSellerCampaignResponse from(BestSellerCampaign campaign) {
        return BestSellerCampaignResponse.builder()
                .id(campaign.getId())
                .kind(campaign.getKind())
                .period(campaign.getPeriod())
                .subject(campaign.getSubject())
                .htmlBody(campaign.getBodyHtml())
                .status(campaign.getStatus())
                .generatedAt(campaign.getGeneratedAt())
                .updatedAt(campaign.getUpdatedAt())
                .sentAt(campaign.getSentAt())
                .sentAdminEmailId(campaign.getSentAdminEmailId())
                .build();
    }
}
