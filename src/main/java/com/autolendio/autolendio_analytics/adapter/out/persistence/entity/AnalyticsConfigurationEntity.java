package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;


import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "analytics_configurations",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "configuration_name"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalyticsConfigurationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "configuration_name", nullable = false, length = 100)
    private String configurationName;

    @Column(nullable = false)
    private String make;

    @Column(nullable = false)
    private String model;

    @Column(nullable = false)
    private String generation;

    @Column(name = "min_ps")
    private Integer minPs;

    @Column(name = "max_ps")
    private Integer maxPs;

    @Column(name = "min_year")
    private Integer minYear;

    @Column(name = "max_year")
    private Integer maxYear;

    @Column(name = "min_km")
    private Integer minKm;

    @Column(name = "max_km")
    private Integer maxKm;

    @Column(length = 50)
    private String fuel;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
        updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}