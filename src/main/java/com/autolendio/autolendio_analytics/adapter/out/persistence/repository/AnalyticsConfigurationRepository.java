package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.AnalyticsConfigurationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AnalyticsConfigurationRepository
        extends JpaRepository<AnalyticsConfigurationEntity, Long> {

    List<AnalyticsConfigurationEntity> findByUserIdOrderByCreatedAtDesc(String userId);
    boolean existsByUserIdAndConfigurationName(String userId, String configurationName);
}