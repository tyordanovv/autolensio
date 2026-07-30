package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth;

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
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant created_at
) {
    public static AuthResponse from(String token, long expiresIn, String userId, String email) {
        return AuthResponse.builder()
                .access_token(token)
                .expires_in(expiresIn)
                .token_type("Bearer")
                .user_id(userId)
                .email(email)
                .created_at(Instant.now())
                .build();
    }
}