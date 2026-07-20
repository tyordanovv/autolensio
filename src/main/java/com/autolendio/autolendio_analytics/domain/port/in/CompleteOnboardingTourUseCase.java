package com.autolendio.autolendio_analytics.domain.port.in;

public interface CompleteOnboardingTourUseCase {
    void complete(String userId, String tourKey);
}
