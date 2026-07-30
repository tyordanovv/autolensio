package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.profile.UserProfileView;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;
import com.autolendio.autolendio_analytics.domain.port.in.auth.GetUserProfileUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserOnboardingProgressPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserSubscriptionPlanQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import com.autolendio.autolendio_analytics.infrastructure.security.SecurityProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class GetUserProfileService implements GetUserProfileUseCase {

    private final UserQueryPort userQueryPort;
    private final UserSubscriptionPlanQueryPort planQueryPort;
    private final UserOnboardingProgressPort onboardingProgressPort;
    private final SecurityProperties securityProperties;

    @Override
    public UserProfileView getProfile(String userId, UserSubscriptionPlan subscriptionPlan) {
        log.debug("Fetching profile for user: {}", userId);

        User user = userQueryPort.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId));

        return toView(user, subscriptionPlan, onboardingProgressPort.findCompletedTourKeys(userId));
    }

    @Override
    public List<UserProfileView> getAllProfiles() {
        log.debug("Fetching all user profiles (admin)");

        // Onboarding progress is a per-dealer UI concern, irrelevant to the admin
        // listing — skip the N extra lookups it would otherwise cost per user.
        return userQueryPort.findAll().stream()
                .map(user -> {
                    UserSubscriptionPlan plan = planQueryPort.findByUserId(user.getId().value())
                            .orElseGet(() -> defaultFreePlan(user.getId().value()));
                    return toView(user, plan, Set.of());
                })
                .toList();
    }

    private UserProfileView toView(User user, UserSubscriptionPlan plan, Set<String> completedOnboardingTours) {
        return new UserProfileView(
                user.getId().value(),
                user.getEmail().value(),
                user.getFirstName(),
                user.getLastName(),
                user.getCreatedAt(),
                user.getLastLoginAt(),
                plan.getPlanType(),
                plan.getModelLimitPerMonth(),
                plan.getQueryLimitPerMonth(),
                securityProperties.isAdmin(user.getEmail().value()),
                completedOnboardingTours,
                user.isMarketingConsent(),
                user.getMarketingConsentUpdatedAt(),
                user.getTermsAcceptedAt(),
                user.getTermsVersion()
        );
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
