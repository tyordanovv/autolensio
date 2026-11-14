package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.car.StorefrontUrls;
import jakarta.validation.constraints.AssertTrue;

/**
 * The profile half of registration, shared by the password form ({@link RegisterRequest}) and the
 * Google completion form ({@link GoogleRegisterRequest}) so both apply the same defaults and the
 * same cross-field checks. The {@code @AssertTrue} getters are inherited by Bean Validation.
 */
public interface RegistrationProfileFields {

    String phone();

    /** "DEALER" or "CARRIER" (case-insensitive); missing/blank means DEALER for older clients. */
    String accountType();

    Boolean officialDealer();

    String dealershipName();

    String dealershipCity();

    String companyName();

    String companyCity();

    String companyEik();

    Boolean marketingConsent();

    String storefrontUrl();

    default User.AccountType accountTypeOrDefault() {
        return "CARRIER".equalsIgnoreCase(accountType()) ? User.AccountType.CARRIER : User.AccountType.DEALER;
    }

    default boolean isCarrier() {
        return accountTypeOrDefault() == User.AccountType.CARRIER;
    }

    default boolean officialDealerOrDefault() {
        return !isCarrier() && Boolean.TRUE.equals(officialDealer());
    }

    // The registration checkbox defaults checked client-side; a missing value (e.g. an older
    // client build) is treated the same way rather than silently opting the user out.
    default boolean marketingConsentOrDefault() {
        return !Boolean.FALSE.equals(marketingConsent());
    }

    /** Normalized storefront URL, or null when none was given — always null for a carrier. */
    default String storefrontUrlOrNull() {
        return isCarrier() ? null : StorefrontUrls.normalize(storefrontUrl());
    }

    // Checked here rather than left to the import: registration can't scan the storefront,
    // so a typo would otherwise only surface after verification, as a failed import.
    @AssertTrue(message = "Storefront link must look like https://<dealer>.mobile.bg")
    default boolean isStorefrontUrlValid() {
        String normalized = storefrontUrlOrNull();
        return normalized == null || StorefrontUrls.isStorefront(normalized);
    }

    default String phoneOrNull() {
        return notBlank(phone()) ? phone().trim() : null;
    }

    @AssertTrue(message = "Dealership name and city are required for official dealerships")
    default boolean isDealershipInfoComplete() {
        return !officialDealerOrDefault()
                || (notBlank(dealershipName()) && notBlank(dealershipCity()));
    }

    default String companyNameOrNull() {
        return isCarrier() && notBlank(companyName()) ? companyName().trim() : null;
    }

    default String companyCityOrNull() {
        return isCarrier() && notBlank(companyCity()) ? companyCity().trim() : null;
    }

    default String companyEikOrNull() {
        return isCarrier() && notBlank(companyEik()) ? companyEik().trim() : null;
    }

    @AssertTrue(message = "Company name, city and phone are required for transport companies")
    default boolean isCompanyInfoComplete() {
        return !isCarrier() || (notBlank(companyName()) && notBlank(companyCity()) && notBlank(phone()));
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
