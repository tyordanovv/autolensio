package com.autolendio.autolendio_analytics.domain.port.out.auth;

import java.util.Set;

public interface UserOnboardingProgressPort {
    Set<String> findCompletedTourKeys(String userId);
    void markComplete(String userId, String tourKey);
}
