package com.autolendio.autolendio_analytics.application.dto.consumer;

/**
 * A market-report request from the public landing page — the same shape for
 * sellers ("how much is my car worth") and buyers ("is this car fairly priced").
 * All strings are raw end-user input — anything rendered into the report
 * email must be HTML-escaped.
 */
public record ConsumerValuationCommand(
        String email,
        String phone,
        String make,
        String model,
        String generation,
        String fuel,
        Boolean allWheelDrive,
        int year,
        Integer km,
        Integer ps
) {}
