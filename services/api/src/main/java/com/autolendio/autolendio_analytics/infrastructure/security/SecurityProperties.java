package com.autolendio.autolendio_analytics.infrastructure.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Set;

@ConfigurationProperties(prefix = "security")
public record SecurityProperties(
        Set<String> adminEmails
) {
    public boolean isAdmin(String email) {
        return adminEmails != null && email != null &&
                adminEmails.stream().anyMatch(admin -> admin.equalsIgnoreCase(email));
    }
}