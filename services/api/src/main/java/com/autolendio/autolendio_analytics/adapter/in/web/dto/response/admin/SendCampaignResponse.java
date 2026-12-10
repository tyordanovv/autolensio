package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin;

import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailResult;

public record SendCampaignResponse(
        String adminEmailId,
        int recipientCount
) {
    public static SendCampaignResponse from(SendAdminEmailResult result) {
        return new SendCampaignResponse(result.emailId(), result.recipientCount());
    }
}
