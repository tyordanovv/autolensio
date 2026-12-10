package com.autolendio.autolendio_analytics.domain.port.in.auth;

import com.autolendio.autolendio_analytics.application.dto.profile.UserProfileView;
import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;

import java.util.List;

public interface GetUserProfileUseCase {
    UserProfileView getProfile(String userId, UserSubscriptionPlan subscriptionPlan);
    List<UserProfileView> getAllProfiles();
}
