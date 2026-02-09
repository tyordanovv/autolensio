package com.autolendio.autolendio_analytics.adapter.in.web.dto.response;

import lombok.Builder;

import java.util.Map;

@Builder
public record ErrorResponse(
        String error,
        String message,
        String timestamp,
        Map<String, Object> details
) {

    private static String now() {
        return java.time.Instant.now().toString();
    }

    public static ErrorResponse of(String error, String message) {
        return ErrorResponse.builder()
                .error(error)
                .message(message)
                .timestamp(now())
                .build();
    }

    public static ErrorResponse withDetails(String error, String message, Map<String, Object> details) {
        return ErrorResponse.builder()
                .error(error)
                .message(message)
                .timestamp(now())
                .details(details)
                .build();
    }
}
