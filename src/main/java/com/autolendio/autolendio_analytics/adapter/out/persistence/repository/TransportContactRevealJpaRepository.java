package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportContactRevealEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.transport.TripContactRevealCountProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface TransportContactRevealJpaRepository extends JpaRepository<TransportContactRevealEntity, Long> {

    @Query("""
        SELECT r.tripId AS tripId, COUNT(r) AS revealCount
        FROM TransportContactRevealEntity r
        WHERE r.tripId IN :tripIds
        GROUP BY r.tripId
        """)
    List<TripContactRevealCountProjection> countGroupedByTripId(@Param("tripIds") Collection<Long> tripIds);
}
