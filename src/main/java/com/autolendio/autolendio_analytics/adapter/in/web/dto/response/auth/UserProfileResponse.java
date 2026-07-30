package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth;

import com.autolendio.autolendio_analytics.application.dto.profile.UserProfileView;
import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;

import java.time.Instant;
import java.util.Set;

@Builder
public record UserProfileResponse(
        String userId,
        String email,
        String firstName,
        String lastName,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant createdAt,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant lastLoginAt,
        UserSubscriptionPlan.PlanType planType,
        int modelLimitPerMonth,
        int queryLimitPerMonth,
        boolean isAdmin,
        Set<String> completedOnboardingTours
) {
    public static UserProfileResponse from(UserProfileView view) {
        return UserProfileResponse.builder()
                .userId(view.userId())
                .email(view.email())
                .firstName(view.firstName())
                .lastName(view.lastName())
                .createdAt(view.createdAt())
                .lastLoginAt(view.lastLoginAt())
                .planType(view.planType())
                .modelLimitPerMonth(view.modelLimitPerMonth())
                .queryLimitPerMonth(view.queryLimitPerMonth())
                .isAdmin(view.isAdmin())
                .completedOnboardingTours(view.completedOnboardingTours())
                .build();
    }
}
