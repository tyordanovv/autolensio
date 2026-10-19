package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth.UpdateEmailPreferencesRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth.EmailPreferencesResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth.UserProfileResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.profile.UserProfileView;
import com.autolendio.autolendio_analytics.domain.port.in.auth.CompleteOnboardingTourUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.auth.GetUserProfileUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.auth.ManageEmailPreferencesUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Slf4j
public class UserProfileController {

    private final GetUserProfileUseCase getUserProfileUseCase;
    private final CompleteOnboardingTourUseCase completeOnboardingTourUseCase;
    private final ManageEmailPreferencesUseCase emailPreferencesUseCase;

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getProfile(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        log.info("Fetching profile for user: {}", userDetails.getUserId());

        UserProfileView view = getUserProfileUseCase.getProfile(
                userDetails.getUserId(),
                userDetails.getSubscriptionPlan()
        );

        return ResponseEntity.ok(UserProfileResponse.from(view));
    }

    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<UserProfileResponse>> getAllProfiles() {
        log.info("Admin fetching all user profiles");

        List<UserProfileResponse> profiles = getUserProfileUseCase.getAllProfiles()
                .stream()
                .map(UserProfileResponse::from)
                .toList();

        return ResponseEntity.ok(profiles);
    }

    @PostMapping("/me/onboarding/{tourKey}")
    public ResponseEntity<Void> completeOnboardingTour(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable String tourKey
    ) {
        log.info("Completing onboarding tour '{}' for user: {}", tourKey, userDetails.getUserId());

        completeOnboardingTourUseCase.complete(userDetails.getUserId(), tourKey);

        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/me/email-preferences")
    public ResponseEntity<EmailPreferencesResponse> updateEmailPreferences(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody UpdateEmailPreferencesRequest request
    ) {
        log.info("Updating email preferences for user: {}, marketingConsent={}, serviceNotifications={}",
                userDetails.getUserId(), request.marketingConsent(), request.serviceNotifications());

        return ResponseEntity.ok(EmailPreferencesResponse.from(emailPreferencesUseCase.updateByUserId(
                userDetails.getUserId(), request.marketingConsent(), request.serviceNotifications())));
    }
}
