package com.autolendio.autolendio_analytics.domain.port.in.auth;

/** Re-sends a fresh verification link to recent registrations that never confirmed their email. */
public interface SendVerificationRemindersUseCase {
    void sendVerificationReminders();
}
