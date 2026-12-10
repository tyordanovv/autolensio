package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import com.autolendio.autolendio_analytics.domain.model.admin.CampaignKind;
import com.autolendio.autolendio_analytics.domain.model.admin.CampaignStatus;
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
@Table(name = "email_campaigns")
@Getter
@Setter
@NoArgsConstructor
public class EmailCampaignEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, updatable = false, length = 32)
    private CampaignKind kind;

    @Column(name = "period", nullable = false, updatable = false, length = 7)
    private String period;

    @Column(name = "subject", nullable = false)
    private String subject;

    @Column(name = "body_html", nullable = false, columnDefinition = "TEXT")
    private String bodyHtml;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CampaignStatus status;

    @Column(name = "generated_at", nullable = false, updatable = false)
    private Instant generatedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "sent_admin_email_id")
    private String sentAdminEmailId;
}
