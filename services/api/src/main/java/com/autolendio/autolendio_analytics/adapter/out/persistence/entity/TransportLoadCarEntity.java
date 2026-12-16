package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.*;

/** One car line of a load (V47): a model, its year, how many of it and whether they run (V48), in the dealer's order. */
@Entity
@Table(name = "transport_load_cars")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransportLoadCarEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "load_id", nullable = false)
    private Long loadId;

    @Column(name = "position", nullable = false)
    private int position;

    @Column(name = "description", nullable = false, length = 120)
    private String description;

    @Column(name = "car_year")
    private Integer year;

    @Column(name = "car_count", nullable = false)
    private int count;

    /** Null only on lines saved before V48. */
    @Column(name = "drivable")
    private Boolean drivable;
}
