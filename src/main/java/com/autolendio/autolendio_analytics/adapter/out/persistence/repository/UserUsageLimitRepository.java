package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserUsageLimitEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserUsageLimitRepository extends JpaRepository<UserUsageLimitEntity, Long> {

    Optional<UserUsageLimitEntity> findByUserIdAndUsageMonth(String userId, String usageMonth);

    List<UserUsageLimitEntity> findAllByUsageMonth(String usageMonth);
}