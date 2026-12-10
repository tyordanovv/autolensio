package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import com.autolendio.autolendio_analytics.domain.model.car.DealerCarStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "dealer_cars",
        indexes = {
                @Index(name = "idx_dealer_cars_user_id",    columnList = "user_id"),
                @Index(name = "idx_dealer_cars_status",     columnList = "status"),
                @Index(name = "idx_dealer_cars_created_at", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DealerCarEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(nullable = false)
    private String make;

    @Column(nullable = false)
    private String model;

    private String generation;

    @Column(nullable = false)
    private Integer year;

    @Column(nullable = false)
    private Integer km;

    @Column(nullable = false)
    private Integer ps;

    @Column(name = "fuel_type", length = 50)
    private String fuelType;

    @Column(length = 50)
    private String gearbox;

    @Column(name = "engine_size", length = 50)
    private String engineSize;

    @Column(length = 100)
    private String color;

    @Column(nullable = false)
    private Boolean awd;

    @Column(nullable = false)
    private Integer price;

    @Column(name = "purchase_price")
    private Integer purchasePrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DealerCarStatus status;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "sold_at")
    private Instant soldAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
