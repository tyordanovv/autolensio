package com.autolendio.autolendio_analytics.infrastructure.security;

import com.autolendio.autolendio_analytics.application.service.govdata.MarketSignalPolicy;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import com.autolendio.autolendio_analytics.infrastructure.mail.MailProperties;
import com.autolendio.autolendio_analytics.infrastructure.mail.NotificationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({SecurityProperties.class, MailProperties.class, AppProperties.class,
        NotificationProperties.class, MarketSignalPolicy.class})
public class ConfigurationPropertiesConfig {
}