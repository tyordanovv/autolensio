package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import com.autolendio.autolendio_analytics.domain.model.system.LifecycleEmail;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "lifecycle_emails")
@Getter
@Setter
@NoArgsConstructor
public class LifecycleEmailEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private String id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "email_type", nullable = false, length = 40)
    private LifecycleEmail.Type emailType;

    @Column(name = "dedupe_key", nullable = false, length = 64)
    private String dedupeKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 20)
    private EmailCategory category;

    @Column(name = "tracking_token", nullable = false, length = 64)
    private String trackingToken;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt;

    @Column(name = "opened_at")
    private Instant openedAt;

    @Column(name = "clicked_at")
    private Instant clickedAt;
}
