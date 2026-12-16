package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A trip's own row. Its stops live in {@link TransportTripStopEntity} as a plain FK-keyed
 * table rather than a JPA {@code @OneToMany} — this codebase composes aggregates explicitly in
 * the adapter layer (see {@code CrmNoteService}'s batched author lookups) rather than relying
 * on JPA relationship mapping.
 */
@Entity
@Table(name = "transport_trips")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransportTripEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "carrier_id", nullable = false)
    private String carrierId;

    @Column(name = "departure_date", nullable = false)
    private LocalDate departureDate;

    @Column(name = "free_spots", nullable = false)
    private int freeSpots;

    @Column(name = "capacity", nullable = false)
    private int capacity;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "price_per_car", precision = 10, scale = 2)
    private BigDecimal pricePerCar;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
