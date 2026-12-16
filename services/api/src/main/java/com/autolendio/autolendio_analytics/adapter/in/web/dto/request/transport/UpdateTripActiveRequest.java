package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.transport;

import jakarta.validation.constraints.NotNull;

/** The trip card's "Активен" switch: false pauses the trip, true puts it back on the board. */
public record UpdateTripActiveRequest(@NotNull Boolean active) {}
