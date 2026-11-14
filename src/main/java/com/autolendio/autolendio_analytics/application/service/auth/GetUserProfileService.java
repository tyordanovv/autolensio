package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.profile.UserProfileView;
import com.autolendio.autolendio_analytics.domain.model.analytics.UserUsageLimit;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;
import com.autolendio.autolendio_analytics.domain.port.in.auth.GetUserProfileUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.UserUsageLimitQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserOnboardingProgressPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserSubscriptionPlanQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import com.autolendio.autolendio_analytics.infrastructure.security.SecurityProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
public class GetUserProfileService implements GetUserProfileUseCase {

    /** The codebase's existing "no cap" sentinel — PREMIUM queries and both ENTERPRISE limits use it. */
    private static final int UNLIMITED = -1;

    private final UserQueryPort userQueryPort;
    private final UserSubscriptionPlanQueryPort planQueryPort;
    private final UserOnboardingProgressPort onboardingProgressPort;
    private final SecurityProperties securityProperties;
    private final UserUsageLimitQueryPort usageLimitQueryPort;

    /** @see com.autolendio.autolendio_analytics.application.service.analytics.ModelAnalyticsQueryService */
    private final boolean quotaEnforced;

    public GetUserProfileService(
            UserQueryPort userQueryPort,
            UserSubscriptionPlanQueryPort planQueryPort,
            UserOnboardingProgressPort onboardingProgressPort,
            SecurityProperties securityProperties,
            UserUsageLimitQueryPort usageLimitQueryPort,
            @Value("${analytics.usage.enforce-quota:false}") boolean quotaEnforced) {
        this.userQueryPort = userQueryPort;
        this.planQueryPort = planQueryPort;
        this.onboardingProgressPort = onboardingProgressPort;
        this.securityProperties = securityProperties;
        this.usageLimitQueryPort = usageLimitQueryPort;
        this.quotaEnforced = quotaEnforced;
    }

    @Override
    public UserProfileView getProfile(String userId, UserSubscriptionPlan subscriptionPlan) {
        log.debug("Fetching profile for user: {}", userId);

        User user = userQueryPort.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId));

        // The dealer's own profile reports the limit that actually applies to them.
        return toView(user, subscriptionPlan, onboardingProgressPort.findCompletedTourKeys(userId), true);
    }

    @Override
    public List<UserProfileView> getAllProfiles() {
        log.debug("Fetching all user profiles (admin)");

        // Onboarding progress is a per-dealer UI concern, irrelevant to the admin
        // listing — skip the N extra lookups it would otherwise cost per user.
        //
        // Limits are reported as configured on the plan, not as currently effective: this is an
        // admin config view ("this dealer is on FREE = 5/50"), and blanking every row to
        // "unlimited" for the duration of the beta would hide the plan the user is actually on.
        //
        // This month's metered usage rides along so the admin can see the limit and how much of it
        // is used side by side. One query for every user, not one per row.
        Map<String, UserUsageLimit> usageByUser = usageLimitQueryPort.findAllByMonth(YearMonth.now()).stream()
                .collect(Collectors.toMap(UserUsageLimit::getUserId, u -> u, (a, b) -> a));

        return userQueryPort.findAll().stream()
                .map(user -> {
                    UserSubscriptionPlan plan = planQueryPort.findByUserId(user.getId().value())
                            .orElseGet(() -> defaultFreePlan(user.getId().value()));
                    UserUsageLimit usage = usageByUser.get(user.getId().value());
                    return toView(user, plan, Set.of(), false,
                            usage != null ? usage.getUniqueModelsQueried() : 0,
                            usage != null ? usage.getTotalQueries() : 0);
                })
                .toList();
    }

    private UserProfileView toView(User user, UserSubscriptionPlan plan,
                                   Set<String> completedOnboardingTours, boolean asEffectiveLimits) {
        return toView(user, plan, completedOnboardingTours, asEffectiveLimits, null, null);
    }

    private UserProfileView toView(User user, UserSubscriptionPlan plan,
                                   Set<String> completedOnboardingTours, boolean asEffectiveLimits,
                                   Integer modelsUsedThisMonth, Integer queriesUsedThisMonth) {
        return new UserProfileView(
                user.getId().value(),
                user.getEmail().value(),
                user.getFirstName(),
                user.getLastName(),
                user.getPhone(),
                user.getAccountType(),
                user.getCompanyName(),
                user.getCompanyCity(),
                user.getCompanyEik(),
                user.isCarrierVerified(),
                user.getCreatedAt(),
                user.getLastLoginAt(),
                plan.getPlanType(),
                asEffectiveLimits ? effectiveLimit(plan.getModelLimitPerMonth()) : plan.getModelLimitPerMonth(),
                asEffectiveLimits ? effectiveLimit(plan.getQueryLimitPerMonth()) : plan.getQueryLimitPerMonth(),
                user.getStorefrontUrl(),
                securityProperties.isAdmin(user.getEmail().value()),
                completedOnboardingTours,
                user.isMarketingConsent(),
                user.getMarketingConsentUpdatedAt(),
                user.isServiceNotifications(),
                user.getLastSeenAt(),
                user.getTermsAcceptedAt(),
                user.getTermsVersion(),
                modelsUsedThisMonth,
                queriesUsedThisMonth,
                quotaEnforced,
                user.isActive(),
                user.hasPassword(),
                user.isGoogleLinked()
        );
    }

    /**
     * The limit that actually applies, which during the beta is none. Usage is still metered, but
     * with {@code analytics.usage.enforce-quota} off nothing is ever rejected — so reporting the
     * plan's nominal cap would put a full red "5/5" meter in front of a dealer who is not in fact
     * blocked. Report the cap only once it can bite.
     */
    private int effectiveLimit(int planLimit) {
        return quotaEnforced ? planLimit : UNLIMITED;
    }

    private UserSubscriptionPlan defaultFreePlan(String userId) {
        return UserSubscriptionPlan.builder()
                .userId(userId)
                .planType(UserSubscriptionPlan.PlanType.FREE)
                .modelLimitPerMonth(UserSubscriptionPlan.PlanType.FREE.getModelLimit())
                .queryLimitPerMonth(UserSubscriptionPlan.PlanType.FREE.getQueryLimit())
                .build();
    }
}
