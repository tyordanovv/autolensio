package com.autolendio.autolendio_analytics.application.dto.profile;

import com.autolendio.autolendio_analytics.domain.model.UserSubscriptionPlan;

import java.time.Instant;

public record UserProfileView(
        String userId,
        String email,
        String firstName,
        String lastName,
        Instant createdAt,
        Instant lastLoginAt,
        UserSubscriptionPlan.PlanType planType,
        int modelLimitPerMonth,
        int queryLimitPerMonth,
        boolean isAdmin
) {}
