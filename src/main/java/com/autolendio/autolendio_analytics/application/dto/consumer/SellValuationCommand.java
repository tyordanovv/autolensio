package com.autolendio.autolendio_analytics.application.dto.consumer;

/**
 * A "how much is my car worth" request from the public landing page.
 * All strings are raw end-user input — anything rendered into the report
 * email must be HTML-escaped.
 */
public record SellValuationCommand(
        String email,
        String phone,
        String make,
        String model,
        String generation,
        String fuel,
        Boolean allWheelDrive,
        int year,
        Integer km
) {}
