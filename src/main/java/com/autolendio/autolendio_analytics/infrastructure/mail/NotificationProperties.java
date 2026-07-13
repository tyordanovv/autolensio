package com.autolendio.autolendio_analytics.infrastructure.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app.notifications")
public record NotificationProperties(List<String> newRegistrationRecipients) {

    public NotificationProperties {
        newRegistrationRecipients = newRegistrationRecipients == null ? List.of() : List.copyOf(newRegistrationRecipients);
    }
}
