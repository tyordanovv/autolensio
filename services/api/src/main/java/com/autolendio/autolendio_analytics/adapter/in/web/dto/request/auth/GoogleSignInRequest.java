package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param credential the ID token Google Identity Services hands the page after sign-in */
public record GoogleSignInRequest(
        @NotBlank @Size(max = 4096) String credential
) {}
