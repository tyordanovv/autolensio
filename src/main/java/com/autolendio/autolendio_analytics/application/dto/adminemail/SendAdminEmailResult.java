package com.autolendio.autolendio_analytics.application.dto.adminemail;

public record SendAdminEmailResult(
        String emailId,
        int recipientCount
) {
}
