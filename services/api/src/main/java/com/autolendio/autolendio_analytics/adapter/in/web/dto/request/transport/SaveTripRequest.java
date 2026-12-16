package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.transport;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SaveTripRequest(
        @NotEmpty @Valid List<TripStopRequest> stops,

        @NotNull @FutureOrPresent
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate departureDate,

        @Min(0) int freeSpots,

        /**
         * Cars the transporter carries in all. Optional so an app from before V46 still saves:
         * null keeps an edited trip's size and gives a new one 8 (or its free spots if more).
         */
        @Min(1) @Max(20) Integer capacity,

        /** Null means the carrier did not state a price ("по договаряне" / negotiable in the UI). */
        @DecimalMin(value = "0", message = "Price per car cannot be negative")
        BigDecimal pricePerCar
) {
    @AssertTrue(message = "A trip needs at least a departure and a destination stop")
    public boolean hasAtLeastTwoStops() {
        return stops != null && stops.size() >= 2;
    }
}
