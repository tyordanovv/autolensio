package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "user_analytics_usage",
        indexes = {
                @Index(name = "idx_user_month", columnList = "user_id, usage_month"),
                @Index(name = "idx_user_model_month", columnList = "user_id, make, model, generation, usage_month")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserAnalyticsUsageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(nullable = false)
    private String make;

    @Column(nullable = false)
    private String model;

    @Column(nullable = false)
    private String generation;

    @Column(name = "usage_month", nullable = false)
    private String usageMonth; // Store as "2025-02" format

    @Column(name = "queried_at", nullable = false)
    private Instant queriedAt;

    @Column(name = "query_fingerprint", nullable = false)
    private String queryFingerprint;

    @PrePersist
    protected void onCreate() {
        if (queriedAt == null) {
            queriedAt = Instant.now();
        }
    }
}