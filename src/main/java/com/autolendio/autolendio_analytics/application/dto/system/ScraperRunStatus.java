package com.autolendio.autolendio_analytics.application.dto.system;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * State of the scraper's single manual-run slot.
 *
 * <p>{@link #UNAVAILABLE} is ours, not the scraper's: it means we could not reach the scraper or
 * could not read its answer. It must stay distinct from {@link #IDLE} — an unreachable scraper is
 * not an idle one, and a UI that conflates the two would offer a "Start run" button that can only
 * fail.
 */
public enum ScraperRunStatus {

    IDLE,
    RUNNING,
    COMPLETED,
    FAILED,
    UNAVAILABLE;

    @JsonValue
    public String wireValue() {
        return name().toLowerCase();
    }

    @JsonCreator
    public static ScraperRunStatus fromWire(String value) {
        if (value == null) {
            return UNAVAILABLE;
        }
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return UNAVAILABLE;
        }
    }
}
