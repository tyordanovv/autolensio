package com.autolendio.autolendio_analytics.application.dto.adminemail;

import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmailRecipient;
import lombok.Builder;

import java.time.Instant;
import java.util.List;

@Builder
public record AdminEmailHistoryView(
        String id,
        String subject,
        String bodyHtml,
        String sentByUserId,
        String senderEmail,
        Instant createdAt,
        List<RecipientView> recipients
) {
    @Builder
    public record RecipientView(
            String userId,
            String email,
            AdminEmailRecipient.DeliveryStatus status,
            String errorMessage,
            Instant sentAt,
            Instant openedAt
    ) {
    }
}
