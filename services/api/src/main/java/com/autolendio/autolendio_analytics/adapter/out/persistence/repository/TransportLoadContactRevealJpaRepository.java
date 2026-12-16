package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.TransportLoadContactRevealEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.transport.LoadContactRevealCountProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface TransportLoadContactRevealJpaRepository extends JpaRepository<TransportLoadContactRevealEntity, Long> {

    @Query("""
        SELECT r.loadId AS loadId, COUNT(r) AS revealCount
        FROM TransportLoadContactRevealEntity r
        WHERE r.loadId IN :loadIds
        GROUP BY r.loadId
        """)
    List<LoadContactRevealCountProjection> countGroupedByLoadId(@Param("loadIds") Collection<Long> loadIds);
}
