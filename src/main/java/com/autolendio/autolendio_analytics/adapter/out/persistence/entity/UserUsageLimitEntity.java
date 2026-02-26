package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "user_usage_limits",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "usage_month"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserUsageLimitEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "usage_month", nullable = false, length = 7)
    private String usageMonth; // Format: "2025-02"

    @Column(name = "unique_models_queried", nullable = false)
    private int uniqueModelsQueried;

    @Column(name = "total_queries", nullable = false)
    private int totalQueries;

    @Column(name = "last_updated", nullable = false)
    private Instant lastUpdated;

    @PrePersist
    @PreUpdate
    protected void onUpdate() {
        if (lastUpdated == null) {
            lastUpdated = Instant.now();
        }
    }
}