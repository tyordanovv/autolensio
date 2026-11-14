package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Completes a Google sign-up: the registration form's profile fields plus the signup token from
 * {@code POST /api/auth/google}. No email (it comes from the token) and no password.
 * First and last name arrive pre-filled from Google but are the user's to correct.
 */
public record GoogleRegisterRequest(
        @NotBlank String signupToken,
        @NotBlank @Size(min = 2, max = 20) String firstName,
        @NotBlank @Size(min = 2, max = 20) String lastName,
        @Size(min = 6, max = 30) String phone,
        String accountType,
        Boolean officialDealer,
        @Size(max = 255) String dealershipName,
        @Size(max = 100) String dealershipCity,
        @Size(max = 255) String companyName,
        @Size(max = 100) String companyCity,
        @Size(max = 20) String companyEik,
        @NotBlank String acceptedTermsVersion,
        Boolean marketingConsent,
        @Size(max = 255) String storefrontUrl
) implements RegistrationProfileFields {
}
