package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "transport_contact_reveals")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransportContactRevealEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trip_id", nullable = false)
    private Long tripId;

    @Column(name = "dealer_id", nullable = false)
    private String dealerId;

    @Column(name = "revealed_at", nullable = false)
    private Instant revealedAt;
}
