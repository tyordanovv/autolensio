package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportTripStopEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface TransportTripStopJpaRepository extends JpaRepository<TransportTripStopEntity, Long> {

    List<TransportTripStopEntity> findByTripIdOrderByPosition(Long tripId);

    /** Batched load for multiple trips at once — callers group the result by tripId themselves. */
    List<TransportTripStopEntity> findByTripIdInOrderByTripIdAscPositionAsc(Collection<Long> tripIds);

    /**
     * One DELETE statement, run at once. A derived deleteByTripId loads the stops and removes them
     * one by one at flush time, and Hibernate runs those removals after the inserts of the new
     * stops (IDENTITY ids are inserted straight away), so re-saving a trip's stops broke
     * uq_transport_trip_stop_position: every trip edit and free-spots change was a 500.
     * flushAutomatically writes the trip's own pending UPDATE first; clearAutomatically drops the
     * stop entities the request had loaded, whose rows are gone.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM TransportTripStopEntity s WHERE s.tripId = :tripId")
    int deleteByTripId(@Param("tripId") Long tripId);
}
