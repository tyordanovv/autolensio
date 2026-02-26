package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserSubscriptionPlanEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserSubscriptionPlanRepository extends JpaRepository<UserSubscriptionPlanEntity, Long> {

    Optional<UserSubscriptionPlanEntity> findByUserId(String userId);
}