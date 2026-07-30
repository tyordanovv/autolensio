package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.user;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserSubscriptionPlanEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserSubscriptionPlanRepository;
import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserSubscriptionPlanQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserSubscriptionPlanQueryAdapter implements UserSubscriptionPlanQueryPort {

    private final UserSubscriptionPlanRepository repository;

    @Override
    public Optional<UserSubscriptionPlan> findByUserId(String userId) {
        log.debug("Finding subscription plan for user: {}", userId);
        return repository.findByUserId(userId)
                .map(this::toDomain);
    }

    private UserSubscriptionPlan toDomain(UserSubscriptionPlanEntity entity) {
        UserSubscriptionPlan.PlanType planType = mapToDomainPlanType(entity.getPlanType());

        return UserSubscriptionPlan.builder()
                .userId(entity.getUserId())
                .planType(planType)
                .modelLimitPerMonth(entity.getModelLimitPerMonth())
                .queryLimitPerMonth(entity.getQueryLimitPerMonth())
                .build();
    }

    private UserSubscriptionPlan.PlanType mapToDomainPlanType(
            UserSubscriptionPlanEntity.PlanType entityPlanType) {
        return switch (entityPlanType) {
            case FREE -> UserSubscriptionPlan.PlanType.FREE;
            case BASIC -> UserSubscriptionPlan.PlanType.BASIC;
            case PREMIUM -> UserSubscriptionPlan.PlanType.PREMIUM;
            case ENTERPRISE -> UserSubscriptionPlan.PlanType.ENTERPRISE;
        };
    }
}