package com.autolendio.autolendio_analytics.domain.port.out.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;

import java.util.Optional;

public interface UserSubscriptionPlanQueryPort {
    Optional<UserSubscriptionPlan> findByUserId(String userId);
}