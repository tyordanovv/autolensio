package com.autolendio.autolendio_analytics.application.dto.auth;

public record ChangePasswordCommand(String userId, String currentPassword, String newPassword) {}
