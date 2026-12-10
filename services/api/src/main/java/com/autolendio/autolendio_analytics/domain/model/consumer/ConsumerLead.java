package com.autolendio.autolendio_analytics.domain.model.consumer;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * An end client (not a registered dealer) who requested a free market report through
 * the public landing page. Identity is (email, intent): the same person may appear
 * once as a seller and once as a buyer, and repeat requests update the same row.
 */
@Getter
@Builder(toBuilder = true)
public class ConsumerLead {

    public enum Intent { SELL, BUY }

    private final String email;
    private final Intent intent;
    private final String phone;
    private final String make;
    private final String model;
    private final String generation;
    private final String fuel;
    private final Boolean allWheelDrive;
    private final Integer year;
    private final Integer km;
    private final Integer ps;
    private final int requestCount;
    private final Instant createdAt;
    private final Instant lastRequestedAt;
}
