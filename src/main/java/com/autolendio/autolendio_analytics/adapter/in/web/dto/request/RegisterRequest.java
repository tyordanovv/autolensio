package com.autolendio.autolendio_analytics.adapter.in.web.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 100) String password,
        @NotBlank @Size(min = 2, max = 20) String firstName,
        @NotBlank @Size(min = 2, max = 20) String lastName,
        @NotBlank @Size(min = 6, max = 30) String phone,
        Boolean officialDealer,
        @Size(max = 255) String dealershipName,
        @Size(max = 100) String dealershipCity
) {
    public boolean officialDealerOrDefault() {
        return Boolean.TRUE.equals(officialDealer);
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
