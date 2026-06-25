package com.autolendio.autolendio_analytics.infrastructure.security;

import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import com.autolendio.autolendio_analytics.infrastructure.mail.MailProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({SecurityProperties.class, MailProperties.class, AppProperties.class})
public class ConfigurationPropertiesConfig {
}