package com.autolendio.autolendio_analytics.application.dto.auth;

/**
 * @param currentSessionId the session of the device changing the password, which stays signed in
 *                         while every other session ends; null ends them all
 */
public record ChangePasswordCommand(String userId, String currentPassword, String newPassword, String currentSessionId) {

    public ChangePasswordCommand(String userId, String currentPassword, String newPassword) {
        this(userId, currentPassword, newPassword, null);
    }
}
