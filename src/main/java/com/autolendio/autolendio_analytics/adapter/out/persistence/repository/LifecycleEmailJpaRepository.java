package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.LifecycleEmailEntity;
import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import com.autolendio.autolendio_analytics.domain.model.system.LifecycleEmail;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface LifecycleEmailJpaRepository extends JpaRepository<LifecycleEmailEntity, String> {

    Optional<LifecycleEmailEntity> findByUserIdAndEmailTypeAndDedupeKey(
            String userId, LifecycleEmail.Type emailType, String dedupeKey);

    boolean existsByUserIdAndEmailType(String userId, LifecycleEmail.Type emailType);

    long countByUserIdAndCategoryAndSentAtAfter(String userId, EmailCategory category, Instant since);

    Optional<LifecycleEmailEntity> findByTrackingToken(String trackingToken);
}
