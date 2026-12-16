package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of POST /api/auth/refresh and POST /api/auth/logout. */
public record RefreshTokenRequest(
        @NotBlank @Size(max = 200) String refreshToken
) {
}
