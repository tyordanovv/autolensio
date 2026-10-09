package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;

import java.time.Instant;

@Builder
public record AuthResponse(
        String access_token,
        long expires_in,
        String token_type,
        String user_id,
        String email,
        /** Lets the frontend route straight to /dealers or /carriers without an extra profile call. */
        User.AccountType account_type,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant created_at
) {
    public static AuthResponse from(String token, long expiresIn, String userId, String email, User.AccountType accountType) {
        return AuthResponse.builder()
                .access_token(token)
                .expires_in(expiresIn)
                .token_type("Bearer")
                .user_id(userId)
                .email(email)
                .account_type(accountType)
                .created_at(Instant.now())
                .build();
    }
}
