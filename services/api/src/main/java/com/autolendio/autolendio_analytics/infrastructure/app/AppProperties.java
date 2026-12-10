package com.autolendio.autolendio_analytics.infrastructure.app;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(String frontendUrl, String apiBaseUrl, String legalTermsVersion) {
}
