package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.domain.port.out.auth.UserOnboardingProgressPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CompleteOnboardingTourServiceTest {

    @Mock private UserOnboardingProgressPort onboardingProgressPort;

    @InjectMocks private CompleteOnboardingTourService service;

    @Test
    void marksAKnownTourComplete() {
        service.complete("u-1", "garage");

        verify(onboardingProgressPort).markComplete("u-1", "garage");
    }

    @Test
    void marksTheGarageImportTourCompleteAsItsOwnKey() {
        service.complete("u-1", "garageImport");

        verify(onboardingProgressPort).markComplete("u-1", "garageImport");
    }

    @Test
    void rejectsAnUnknownTourKeyWithoutTouchingThePort() {
        assertThrows(IllegalArgumentException.class,
                () -> service.complete("u-1", "not-a-real-tour"));

        verify(onboardingProgressPort, never()).markComplete(anyString(), anyString());
    }
}
