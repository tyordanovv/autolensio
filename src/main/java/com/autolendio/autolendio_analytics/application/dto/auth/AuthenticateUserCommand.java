package com.autolendio.autolendio_analytics.application.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record AuthenticateUserCommand(
        @NotBlank @Email String email,
        @NotBlank String password
) {}