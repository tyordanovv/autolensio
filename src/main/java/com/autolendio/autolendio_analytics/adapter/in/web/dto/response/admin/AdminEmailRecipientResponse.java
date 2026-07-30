package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin;

import com.autolendio.autolendio_analytics.application.dto.adminemail.AdminEmailHistoryView;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;

import java.time.Instant;

@Builder
public record AdminEmailRecipientResponse(
        String userId,
        String email,
        String status,
        String errorMessage,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant sentAt,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant openedAt,
        boolean opened
) {
    public static AdminEmailRecipientResponse from(AdminEmailHistoryView.RecipientView view) {
        return AdminEmailRecipientResponse.builder()
                .userId(view.userId())
                .email(view.email())
                .status(view.status().name())
                .errorMessage(view.errorMessage())
                .sentAt(view.sentAt())
                .openedAt(view.openedAt())
                .opened(view.openedAt() != null)
                .build();
    }
}
