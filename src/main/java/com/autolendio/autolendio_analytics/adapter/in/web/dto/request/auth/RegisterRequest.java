package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Password registration. Defaults and cross-field checks live in {@link RegistrationProfileFields}. */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 100) String password,
        @NotBlank @Size(min = 2, max = 20) String firstName,
        @NotBlank @Size(min = 2, max = 20) String lastName,
        // The registration form requires a phone, but the API keeps it optional —
        // pre-existing accounts have no phone and must stay valid.
        @Size(min = 6, max = 30) String phone,
        // "DEALER" or "CARRIER" (case-insensitive). Missing/blank defaults to DEALER so
        // older clients that have never heard of carriers keep registering dealers.
        String accountType,
        Boolean officialDealer,
        @Size(max = 255) String dealershipName,
        @Size(max = 100) String dealershipCity,
        // Carrier company fields — required when accountType is CARRIER, see isCompanyInfoComplete.
        @Size(max = 255) String companyName,
        @Size(max = 100) String companyCity,
        @Size(max = 20) String companyEik,
        @NotBlank String acceptedTermsVersion,
        Boolean marketingConsent,
        // Optional: a used-car dealer's mobile.bg storefront, imported once they verify.
        @Size(max = 255) String storefrontUrl
) implements RegistrationProfileFields {
}
