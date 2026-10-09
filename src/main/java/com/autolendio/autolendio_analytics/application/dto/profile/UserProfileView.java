package com.autolendio.autolendio_analytics.application.dto.profile;

import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;

import java.time.Instant;
import java.util.Set;

public record UserProfileView(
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
        Instant createdAt,
        Instant lastLoginAt,
        UserSubscriptionPlan.PlanType planType,
        int modelLimitPerMonth,
        int queryLimitPerMonth,
        /** Connected mobile.bg storefront, or null when the dealer has never run an import. */
        String storefrontUrl,
        boolean isAdmin,
        Set<String> completedOnboardingTours,
        boolean marketingConsent,
        Instant marketingConsentUpdatedAt,
        Instant termsAcceptedAt,
        String termsVersion
) {}
