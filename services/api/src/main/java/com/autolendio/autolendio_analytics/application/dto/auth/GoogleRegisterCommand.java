package com.autolendio.autolendio_analytics.application.dto.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.User;

/**
 * Completes a Google sign-up. Same profile fields as {@link RegisterUserCommand}, but the email
 * and identity come from {@code signupToken}, never from the client, and there is no password.
 */
public record GoogleRegisterCommand(
        String signupToken,
        String firstName,
        String lastName,
        String phone,
        User.AccountType accountType,
        boolean officialDealer,
        String dealershipName,
        String dealershipCity,
        String storefrontUrl,
        String companyName,
        String companyCity,
        String companyEik,
        String acceptedTermsVersion,
        boolean marketingConsent
) {}
