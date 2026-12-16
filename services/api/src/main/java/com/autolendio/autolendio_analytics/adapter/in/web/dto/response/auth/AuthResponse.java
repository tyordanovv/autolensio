package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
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
        Instant created_at,
        /** Where to land after email verification; omitted everywhere else. */
        @JsonInclude(JsonInclude.Include.NON_NULL)
        String next_path,
        /**
         * Swapped at POST /api/auth/refresh for a new access token and a new refresh token, so the
         * app stays signed in for weeks instead of a day. Works once. Never put it in a URL or a log.
         */
        @JsonInclude(JsonInclude.Include.NON_NULL)
        String refresh_token
) {
    public AuthResponse withNextPath(String nextPath) {
        return new AuthResponse(access_token, expires_in, token_type, user_id, email, account_type, created_at,
                nextPath, refresh_token);
    }

    /** Everything a sign-in, an email verification or a refresh hands the app. */
    public static AuthResponse of(AuthResult result) {
        return AuthResponse.builder()
                .access_token(result.token())
                .expires_in(result.expiresIn())
                .token_type("Bearer")
                .user_id(result.userId())
                .email(result.email())
                .account_type(result.accountType())
                .created_at(Instant.now())
                .next_path(result.nextPath())
                .refresh_token(result.refreshToken())
                .build();
    }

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
