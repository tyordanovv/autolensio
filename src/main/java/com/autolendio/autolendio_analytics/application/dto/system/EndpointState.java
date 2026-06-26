package com.autolendio.autolendio_analytics.application.dto.system;

public record EndpointState(
        String endpointId,
        long successCount,
        long failureCount,
        Double lastDurationSeconds
) {}