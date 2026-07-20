package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserOnboardingProgressEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserOnboardingProgressRepository
        extends JpaRepository<UserOnboardingProgressEntity, UserOnboardingProgressEntity.Pk> {

    List<UserOnboardingProgressEntity> findByUserId(String userId);
}
