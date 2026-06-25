package com.autolendio.autolendio_analytics.application.dto.auth;

public record ResetPasswordCommand(String token, String newPassword) {
}
