package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.domain.port.in.auth.CompleteOnboardingTourUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserOnboardingProgressPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class CompleteOnboardingTourService implements CompleteOnboardingTourUseCase {

    // Mirrors the tour ids defined in the frontend's src/config/tours.ts.
    private static final Set<String> VALID_TOUR_KEYS = Set.of("dashboard", "search", "garageImport", "garage");

    private final UserOnboardingProgressPort onboardingProgressPort;

    @Override
    public void complete(String userId, String tourKey) {
        if (!VALID_TOUR_KEYS.contains(tourKey)) {
            throw new IllegalArgumentException("Unknown onboarding tour: " + tourKey);
        }

        log.debug("Marking onboarding tour '{}' complete for user: {}", tourKey, userId);
        onboardingProgressPort.markComplete(userId, tourKey);
    }
}
