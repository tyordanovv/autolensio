package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.transport;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A dealer's load, as posted or edited. Country codes, the 20-car total and the rest of the rules
 * are checked again by {@code TransportLoad.validate}; this record only catches what is missing or
 * malformed.
 */
public record SaveLoadRequest(
        @NotBlank String fromCountry,
        @NotBlank @Size(max = 100) String fromCity,
        @NotBlank String toCountry,
        @NotBlank @Size(max = 100) String toCity,

        /** May already have started (a window that opened yesterday still holds); only its end must be ahead. */
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate pickupFrom,

        @NotNull @FutureOrPresent @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate pickupTo,

        /** The cars in the dealer's order: one line per model, each with how many of it. */
        @NotEmpty @Size(max = 20) @Valid List<@NotNull CarRequest> cars,

        /** Null means no price stated: carriers make an offer by phone. */
        @DecimalMin(value = "0", message = "Price per car cannot be negative")
        BigDecimal pricePerCar
) {
    public record CarRequest(
            @NotBlank @Size(max = 120) String description,
            /** Null when the dealer leaves it out. */
            Integer year,
            @Min(1) @Max(20) int count,
            /** Whether these cars can be driven onto the transporter; false means they have to be winched. Required. */
            @NotNull Boolean drivable
    ) {}
}
