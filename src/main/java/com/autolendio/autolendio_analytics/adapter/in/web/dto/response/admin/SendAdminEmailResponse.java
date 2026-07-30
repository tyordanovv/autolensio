package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin;

import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailResult;

public record SendAdminEmailResponse(
        String emailId,
        int recipientCount,
        String status
) {
    public static SendAdminEmailResponse from(SendAdminEmailResult result) {
        return new SendAdminEmailResponse(result.emailId(), result.recipientCount(), "DISPATCHING");
    }
}
