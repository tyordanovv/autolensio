package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportTripEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface TransportTripJpaRepository extends JpaRepository<TransportTripEntity, Long> {

    List<TransportTripEntity> findByCarrierId(String carrierId);

    /**
     * Candidate rows for a dealer search. Free-spots filtering and route matching both happen
     * in Java (see TransportTripQueryPort) — this only narrows by date, which the index on
     * (departure_date, free_spots) covers.
     */
    List<TransportTripEntity> findByDepartureDateGreaterThanEqual(LocalDate after);
}
