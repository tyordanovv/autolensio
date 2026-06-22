package com.autolendio.autolendio_analytics.domain.port.in;

import com.autolendio.autolendio_analytics.application.dto.profile.UserProfileView;
import com.autolendio.autolendio_analytics.domain.model.UserSubscriptionPlan;

public interface GetUserProfileUseCase {
    UserProfileView getProfile(String userId, UserSubscriptionPlan subscriptionPlan);
}
