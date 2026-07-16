package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.AnalyticsConfigurationEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.admin.UserCountProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AnalyticsConfigurationRepository
        extends JpaRepository<AnalyticsConfigurationEntity, Long> {

    List<AnalyticsConfigurationEntity> findByUserIdOrderByCreatedAtDesc(String userId);

    @Query("""
        SELECT c.userId AS userId, COUNT(c) AS count
        FROM AnalyticsConfigurationEntity c
        GROUP BY c.userId
        """)
    List<UserCountProjection> countGroupedByUserId();
}