package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "car_generations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uc_generation",
                        columnNames = {"make", "model", "generation_name"})
        },
        indexes = {
                @Index(name = "idx_gen_make_model", columnList = "make, model, generation_name"),
                @Index(name = "idx_gen_name", columnList = "generation_name")
        })
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CarGenerationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String make;

    @Column(nullable = false)
    private String model;

    @Column(name = "generation_name")
    private String generationName;

    @Column(name = "start_year")
    private Integer startYear;

    @Column(name = "end_year")
    private Integer endYear;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "image_url", length = 1024)
    private String imageUrl;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}