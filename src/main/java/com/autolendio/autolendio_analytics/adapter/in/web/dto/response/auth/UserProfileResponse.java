package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth;

import com.autolendio.autolendio_analytics.application.dto.profile.UserProfileView;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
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
        /** Contact phone from registration; null for accounts that never gave one. */
        String phone,
        User.AccountType accountType,
        /** Carrier company fields; null for DEALER accounts. */
        String companyName,
        String companyCity,
        String companyEik,
        boolean carrierVerified,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant createdAt,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant lastLoginAt,
        UserSubscriptionPlan.PlanType planType,
        int modelLimitPerMonth,
        int queryLimitPerMonth,
        /** Connected mobile.bg storefront, or null when the dealer has never run an import. */
        String storefrontUrl,
        boolean isAdmin,
        Set<String> completedOnboardingTours,
        boolean marketingConsent,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant marketingConsentUpdatedAt,
        boolean serviceNotifications,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant lastSeenAt,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant termsAcceptedAt,
        String termsVersion,
        /** This month's metered usage — admin listing only, null on {@code /me}. */
        Integer modelsUsedThisMonth,
        Integer queriesUsedThisMonth,
        boolean quotaEnforced,
        boolean active,
        /** False for a Google-created account that has never set a password (it uses "forgot password" to set one). */
        boolean hasPassword,
        boolean googleLinked
) {
    public static UserProfileResponse from(UserProfileView view) {
        return UserProfileResponse.builder()
                .userId(view.userId())
                .email(view.email())
                .firstName(view.firstName())
                .lastName(view.lastName())
                .phone(view.phone())
                .accountType(view.accountType())
                .companyName(view.companyName())
                .companyCity(view.companyCity())
                .companyEik(view.companyEik())
                .carrierVerified(view.carrierVerified())
                .createdAt(view.createdAt())
                .lastLoginAt(view.lastLoginAt())
                .planType(view.planType())
                .modelLimitPerMonth(view.modelLimitPerMonth())
                .queryLimitPerMonth(view.queryLimitPerMonth())
                .storefrontUrl(view.storefrontUrl())
                .isAdmin(view.isAdmin())
                .completedOnboardingTours(view.completedOnboardingTours())
                .marketingConsent(view.marketingConsent())
                .marketingConsentUpdatedAt(view.marketingConsentUpdatedAt())
                .serviceNotifications(view.serviceNotifications())
                .lastSeenAt(view.lastSeenAt())
                .termsAcceptedAt(view.termsAcceptedAt())
                .termsVersion(view.termsVersion())
                .modelsUsedThisMonth(view.modelsUsedThisMonth())
                .queriesUsedThisMonth(view.queriesUsedThisMonth())
                .quotaEnforced(view.quotaEnforced())
                .active(view.active())
                .hasPassword(view.hasPassword())
                .googleLinked(view.googleLinked())
                .build();
    }
}
