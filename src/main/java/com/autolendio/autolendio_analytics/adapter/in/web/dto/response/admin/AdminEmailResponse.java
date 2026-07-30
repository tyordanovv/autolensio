package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin;

import com.autolendio.autolendio_analytics.application.dto.adminemail.AdminEmailHistoryView;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;

import java.time.Instant;
import java.util.List;

@Builder
public record AdminEmailResponse(
        String id,
        String subject,
        String htmlBody,
        SentBy sentBy,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant sentAt,
        List<AdminEmailRecipientResponse> recipients
) {
    public record SentBy(String userId, String email) {
    }

    public static AdminEmailResponse from(AdminEmailHistoryView view) {
        return AdminEmailResponse.builder()
                .id(view.id())
                .subject(view.subject())
                .htmlBody(view.bodyHtml())
                .sentBy(new SentBy(view.sentByUserId(), view.senderEmail()))
                .sentAt(view.createdAt())
                .recipients(view.recipients().stream()
                        .map(AdminEmailRecipientResponse::from)
                        .toList())
                .build();
    }
}
