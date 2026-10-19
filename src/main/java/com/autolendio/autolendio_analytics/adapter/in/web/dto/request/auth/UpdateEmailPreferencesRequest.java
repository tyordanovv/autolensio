package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth;

/**
 * Either switch may be omitted (null = leave unchanged), so the marketing-only clients that
 * predate {@code serviceNotifications} keep working unmodified.
 */
public record UpdateEmailPreferencesRequest(Boolean marketingConsent, Boolean serviceNotifications) {}
