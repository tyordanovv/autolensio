package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportLoadEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface TransportLoadJpaRepository extends JpaRepository<TransportLoadEntity, Long> {

    List<TransportLoadEntity> findByDealerId(String dealerId);

    /** Served by the partial index idx_transport_loads_open (V45). */
    List<TransportLoadEntity> findByClosedAtIsNullAndPickupToGreaterThanEqual(LocalDate date);
}
