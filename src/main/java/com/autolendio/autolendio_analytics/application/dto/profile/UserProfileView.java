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
        /** Opt-out for product notifications (onboarding, garage); independent of marketing. */
        boolean serviceNotifications,
        /** Last authenticated request, at most an hour stale; null until first seen after V40. */
        Instant lastSeenAt,
        Instant termsAcceptedAt,
        String termsVersion,
        /**
         * Metered usage this month — filled for the admin listing only, null on a dealer's own
         * profile. Read-only: shown next to the plan limits so an admin can see who is near or
         * past them; nothing here changes how the quota is applied.
         */
        Integer modelsUsedThisMonth,
        Integer queriesUsedThisMonth,
        /** Whether over-quota queries are actually rejected ({@code analytics.usage.enforce-quota}). */
        boolean quotaEnforced,
        /** Email verified / account active — "send to all active users" goes only to these. */
        boolean active,
        /** False for a Google-created account that has never set a password. */
        boolean hasPassword,
        boolean googleLinked
) {}
