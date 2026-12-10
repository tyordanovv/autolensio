package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.transport;

import com.autolendio.autolendio_analytics.domain.model.transport.SupportedCountries;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TripStopRequest(
        @NotBlank @Size(min = 2, max = 2) String countryCode,
        @NotBlank @Size(max = 100) String city
) {
    @AssertTrue(message = "Unsupported country code")
    public boolean isCountryCodeSupported() {
        return SupportedCountries.isSupported(countryCode);
    }
}
