package com.autolendio.autolendio_analytics.domain.model.admin;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class AdminEmailRecipient {
    private final String id;
    private final String adminEmailId;
    private final String userId;
    private final String recipientEmail;
    private final DeliveryStatus status;
    private final String errorMessage;
    private final String trackingToken;
    private final Instant sentAt;
    private final Instant openedAt;

    public static AdminEmailRecipient create(String adminEmailId, String userId, String recipientEmail) {
        return AdminEmailRecipient.builder()
                .id(UUID.randomUUID().toString())
                .adminEmailId(adminEmailId)
                .userId(userId)
                .recipientEmail(recipientEmail)
                .status(DeliveryStatus.PENDING)
                .trackingToken(UUID.randomUUID().toString().replace("-", ""))
                .build();
    }

    public boolean isOpened() {
        return openedAt != null;
    }

    public enum DeliveryStatus {
        PENDING,
        SENT,
        FAILED
    }
}
