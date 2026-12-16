package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportLoadCarEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface TransportLoadCarJpaRepository extends JpaRepository<TransportLoadCarEntity, Long> {

    List<TransportLoadCarEntity> findByLoadIdOrderByPosition(Long loadId);

    /** Batched load for many loads at once: callers group the result by loadId themselves. */
    List<TransportLoadCarEntity> findByLoadIdInOrderByLoadIdAscPositionAsc(Collection<Long> loadIds);

    /**
     * One DELETE statement, run at once, for the same reason as
     * {@link TransportTripStopJpaRepository#deleteByTripId}: a derived delete removes the rows at
     * flush, after the new lines' IDENTITY inserts, and uq_transport_load_car_position rejects them.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM TransportLoadCarEntity c WHERE c.loadId = :loadId")
    int deleteByLoadId(@Param("loadId") Long loadId);
}
