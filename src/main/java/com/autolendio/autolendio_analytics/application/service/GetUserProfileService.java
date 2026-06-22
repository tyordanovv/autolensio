package com.autolendio.autolendio_analytics.application.service;

import com.autolendio.autolendio_analytics.application.dto.profile.UserProfileView;
import com.autolendio.autolendio_analytics.domain.model.User;
import com.autolendio.autolendio_analytics.domain.model.UserSubscriptionPlan;
import com.autolendio.autolendio_analytics.domain.port.in.GetUserProfileUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class GetUserProfileService implements GetUserProfileUseCase {

    private final UserQueryPort userQueryPort;

    @Override
    public UserProfileView getProfile(String userId, UserSubscriptionPlan subscriptionPlan) {
        log.debug("Fetching profile for user: {}", userId);

        User user = userQueryPort.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId));

        return new UserProfileView(
                user.getId().value(),
                user.getEmail().value(),
                user.getFirstName(),
                user.getLastName(),
                user.getCreatedAt(),
                subscriptionPlan.getPlanType(),
                subscriptionPlan.getModelLimitPerMonth(),
                subscriptionPlan.getQueryLimitPerMonth()
        );
    }
}
