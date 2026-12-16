package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "transport_load_contact_reveals")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransportLoadContactRevealEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "load_id", nullable = false)
    private Long loadId;

    @Column(name = "carrier_id", nullable = false)
    private String carrierId;

    @Column(name = "revealed_at", nullable = false)
    private Instant revealedAt;
}
