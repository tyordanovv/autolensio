package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth;

import com.autolendio.autolendio_analytics.domain.model.car.StorefrontUrls;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 100) String password,
        @NotBlank @Size(min = 2, max = 20) String firstName,
        @NotBlank @Size(min = 2, max = 20) String lastName,
        // The registration form requires a phone, but the API keeps it optional —
        // pre-existing accounts have no phone and must stay valid.
        @Size(min = 6, max = 30) String phone,
        Boolean officialDealer,
        @Size(max = 255) String dealershipName,
        @Size(max = 100) String dealershipCity,
        @NotBlank String acceptedTermsVersion,
        Boolean marketingConsent,
        // Optional: a used-car dealer's mobile.bg storefront, imported once they verify.
        @Size(max = 255) String storefrontUrl
) {
    public boolean officialDealerOrDefault() {
        return Boolean.TRUE.equals(officialDealer);
    }

    // The registration checkbox defaults checked client-side; a missing value (e.g. an older
    // client build) is treated the same way rather than silently opting the user out.
    public boolean marketingConsentOrDefault() {
        return !Boolean.FALSE.equals(marketingConsent);
    }

    /** Normalized storefront URL, or null when none was given. */
    public String storefrontUrlOrNull() {
        return StorefrontUrls.normalize(storefrontUrl);
    }

    // Checked here rather than left to the import: registration can't scan the storefront,
    // so a typo would otherwise only surface after verification, as a failed import.
    @AssertTrue(message = "Storefront link must look like https://<dealer>.mobile.bg")
    public boolean isStorefrontUrlValid() {
        String normalized = storefrontUrlOrNull();
        return normalized == null || StorefrontUrls.isStorefront(normalized);
    }

    public String phoneOrNull() {
        return notBlank(phone) ? phone.trim() : null;
    }

    @AssertTrue(message = "Dealership name and city are required for official dealerships")
    public boolean isDealershipInfoComplete() {
        return !officialDealerOrDefault()
                || (notBlank(dealershipName) && notBlank(dealershipCity));
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
