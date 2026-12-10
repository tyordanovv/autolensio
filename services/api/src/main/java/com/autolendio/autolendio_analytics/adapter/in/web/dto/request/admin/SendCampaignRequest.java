package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin;

import java.util.List;

public record SendCampaignRequest(
        List<String> recipientUserIds,
        Boolean sendToAllActive
) {
    public boolean sendToAllActiveOrDefault() {
        return Boolean.TRUE.equals(sendToAllActive);
    }
}
