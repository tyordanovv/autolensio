package com.autolendio.autolendio_analytics.domain.model.admin;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class AdminEmail {
    private final String id;
    private final String subject;
    private final String bodyHtml;
    private final String sentByUserId;
    private final Instant createdAt;

    public static AdminEmail create(String subject, String bodyHtml, String sentByUserId) {
        return AdminEmail.builder()
                .id(UUID.randomUUID().toString())
                .subject(subject)
                .bodyHtml(bodyHtml)
                .sentByUserId(sentByUserId)
                .createdAt(Instant.now())
                .build();
    }
}
