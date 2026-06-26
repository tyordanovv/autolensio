package com.autolendio.autolendio_analytics.application.dto.system;

import java.time.Instant;

public record SystemStateDto(
        ScraperState scraper,
        Instant serverTime
) {
}