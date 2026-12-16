package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.transport;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A dealer's load, as posted or edited. Country codes and the rest of the rules are checked
 * again by {@code TransportLoad.validate}; this record only catches what is missing or malformed.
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

        @NotBlank @Size(max = 120) String carDescription,

        /** Null when the dealer leaves it out. */
        Integer carYear,

        @Min(1) @Max(20) int carCount,

        /** Null means no price stated: carriers make an offer by phone. */
        @DecimalMin(value = "0", message = "Price per car cannot be negative")
        BigDecimal pricePerCar
) {}
