package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportTripStopEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface TransportTripStopJpaRepository extends JpaRepository<TransportTripStopEntity, Long> {

    List<TransportTripStopEntity> findByTripIdOrderByPosition(Long tripId);

    /** Batched load for multiple trips at once — callers group the result by tripId themselves. */
    List<TransportTripStopEntity> findByTripIdInOrderByTripIdAscPositionAsc(Collection<Long> tripIds);

    void deleteByTripId(Long tripId);
}
