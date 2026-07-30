package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import com.autolendio.autolendio_analytics.domain.model.consumer.ConsumerLead;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.Instant;

@Entity
@Table(name = "consumer_leads")
@IdClass(ConsumerLeadEntity.Pk.class)
@Getter
@Setter
@NoArgsConstructor
public class ConsumerLeadEntity {

    @Id
    @Column(name = "email", nullable = false)
    private String email;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "intent", nullable = false, length = 10)
    private ConsumerLead.Intent intent;

    @Column(name = "phone")
    private String phone;

    @Column(name = "make", nullable = false)
    private String make;

    @Column(name = "model", nullable = false)
    private String model;

    @Column(name = "generation", nullable = false)
    private String generation;

    @Column(name = "fuel")
    private String fuel;

    @Column(name = "all_wheel_drive")
    private Boolean allWheelDrive;

    @Column(name = "year", nullable = false)
    private Integer year;

    @Column(name = "km")
    private Integer km;

    @Column(name = "ps")
    private Integer ps;

    @Column(name = "request_count", nullable = false)
    private int requestCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_requested_at", nullable = false)
    private Instant lastRequestedAt;

    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Pk implements Serializable {
        private String email;
        private ConsumerLead.Intent intent;
    }
}
