package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.UserSubscriptionPlan;

import java.util.Optional;

public interface UserSubscriptionPlanQueryPort {
    Optional<UserSubscriptionPlan> findByUserId(String userId);
}