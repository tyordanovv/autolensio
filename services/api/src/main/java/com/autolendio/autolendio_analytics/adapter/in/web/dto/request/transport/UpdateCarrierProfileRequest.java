package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.transport;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Same limits as carrier registration ({@code RegisterRequest}), so a valid sign-up stays editable. */
public record UpdateCarrierProfileRequest(
        @NotBlank @Size(max = 255) String companyName,
        @NotBlank @Size(max = 100) String companyCity,
        @Size(max = 20) String companyEik,
        @NotBlank @Size(min = 6, max = 30) String phone
) {
}
