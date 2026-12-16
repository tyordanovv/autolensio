package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "transport_loads")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransportLoadEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dealer_id", nullable = false)
    private String dealerId;

    @Column(name = "from_country", nullable = false, length = 2)
    private String fromCountry;

    @Column(name = "from_city", nullable = false, length = 100)
    private String fromCity;

    @Column(name = "to_country", nullable = false, length = 2)
    private String toCountry;

    @Column(name = "to_city", nullable = false, length = 100)
    private String toCity;

    @Column(name = "pickup_from", nullable = false)
    private LocalDate pickupFrom;

    @Column(name = "pickup_to", nullable = false)
    private LocalDate pickupTo;

    @Column(name = "car_description", nullable = false, length = 120)
    private String carDescription;

    @Column(name = "car_year")
    private Integer carYear;

    @Column(name = "car_count", nullable = false)
    private int carCount;

    @Column(name = "price_per_car", precision = 10, scale = 2)
    private BigDecimal pricePerCar;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
