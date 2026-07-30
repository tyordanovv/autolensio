package com.autolendio.autolendio_analytics.domain.port.in.auth;

public interface CompleteOnboardingTourUseCase {
    void complete(String userId, String tourKey);
}
