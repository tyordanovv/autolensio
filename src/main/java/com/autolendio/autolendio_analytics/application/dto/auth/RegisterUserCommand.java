package com.autolendio.autolendio_analytics.application.dto.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterUserCommand(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 100) String password,
        @NotBlank @Size(min = 2, max = 20) String firstName,
        @NotBlank @Size(min = 2, max = 20) String lastName,
        @Size(min = 6, max = 30) String phone,
        @NotNull User.AccountType accountType,
        boolean officialDealer,
        String dealershipName,
        String dealershipCity,
        String storefrontUrl,
        /** Transport company fields. Only meaningful when {@code accountType == CARRIER}. */
        String companyName,
        String companyCity,
        String companyEik,
        @NotBlank String acceptedTermsVersion,
        boolean marketingConsent
) {}
