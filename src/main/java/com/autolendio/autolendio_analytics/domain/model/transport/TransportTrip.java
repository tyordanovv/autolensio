package com.autolendio.autolendio_analytics.domain.model.transport;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * A groupage trip posted by a carrier: an ordered route (origin → optional transit stops →
 * destination) with a free-spot count the carrier keeps current, and an optional price per
 * car. A dealer's "from X to Y" search is answered by {@link #matchesRoute}, not by SQL — see
 * {@code TransportTripQueryPort} for why.
 */
@Value
@Builder(toBuilder = true)
public class TransportTrip {

    Long id;
    /** The carrier (a CARRIER-account user id) who posted this trip. */
    String carrierId;
    /** Ordered position 0..n-1: position 0 is the origin, the last is the final destination. */
    List<TripStop> stops;
    LocalDate departureDate;
    int freeSpots;
    /** Null means the carrier did not state a price ("по договаряне" / negotiable in the UI). */
    BigDecimal pricePerCar;
    Instant createdAt;
    Instant updatedAt;

    public record TripStop(int position, String countryCode, String city) {}

    public static TransportTrip create(String carrierId, List<TripStop> stops, LocalDate departureDate,
                                        int freeSpots, BigDecimal pricePerCar) {
        validate(stops, departureDate, freeSpots, pricePerCar);

        Instant now = Instant.now();
        return TransportTrip.builder()
                .carrierId(carrierId)
                .stops(normalize(stops))
                .departureDate(departureDate)
                .freeSpots(freeSpots)
                .pricePerCar(pricePerCar)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    public TransportTrip edit(List<TripStop> stops, LocalDate departureDate, int freeSpots, BigDecimal pricePerCar) {
        validate(stops, departureDate, freeSpots, pricePerCar);

        return toBuilder()
                .stops(normalize(stops))
                .departureDate(departureDate)
                .freeSpots(freeSpots)
                .pricePerCar(pricePerCar)
                .updatedAt(Instant.now())
                .build();
    }

    /** The one-tap +/- action in "Моите курсове" — deliberately its own, narrower operation. */
    public TransportTrip withFreeSpots(int freeSpots) {
        if (freeSpots < 0) {
            throw new IllegalArgumentException("Free spots cannot be negative");
        }
        return toBuilder()
                .freeSpots(freeSpots)
                .updatedAt(Instant.now())
                .build();
    }

    /**
     * True when this trip's route carries a car from {@code fromCountry} to {@code toCountry} —
     * i.e. some stop at {@code fromCountry} is followed, later in the route, by a stop at
     * {@code toCountry}. This is the groupage rule: a carrier that picks up along the way
     * matches a search even when neither country is the trip's absolute origin/destination.
     * Stop count per trip is tiny (a handful), so the naive O(n²) pair scan is simpler than it's
     * worth optimizing.
     */
    public boolean matchesRoute(String fromCountry, String toCountry) {
        for (int i = 0; i < stops.size(); i++) {
            if (!stops.get(i).countryCode().equalsIgnoreCase(fromCountry)) {
                continue;
            }
            for (int j = i + 1; j < stops.size(); j++) {
                if (stops.get(j).countryCode().equalsIgnoreCase(toCountry)) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isSearchable(LocalDate today) {
        return freeSpots > 0 && !departureDate.isBefore(today);
    }

    private static void validate(List<TripStop> stops, LocalDate departureDate, int freeSpots, BigDecimal pricePerCar) {
        if (stops == null || stops.size() < 2) {
            throw new IllegalArgumentException("A trip needs at least a departure and a destination stop");
        }
        for (TripStop stop : stops) {
            if (stop.countryCode() == null || !SupportedCountries.isSupported(stop.countryCode())) {
                throw new IllegalArgumentException("Unsupported country code: " + (stop == null ? null : stop.countryCode()));
            }
            if (stop.city() == null || stop.city().isBlank()) {
                throw new IllegalArgumentException("Every stop needs a city");
            }
        }
        if (departureDate == null) {
            throw new IllegalArgumentException("Departure date is required");
        }
        if (freeSpots < 0) {
            throw new IllegalArgumentException("Free spots cannot be negative");
        }
        if (pricePerCar != null && pricePerCar.signum() < 0) {
            throw new IllegalArgumentException("Price per car cannot be negative");
        }
    }

    /** Reassigns position = list index rather than trusting client-sent values. */
    private static List<TripStop> normalize(List<TripStop> stops) {
        return java.util.stream.IntStream.range(0, stops.size())
                .mapToObj(i -> new TripStop(i, stops.get(i).countryCode().toUpperCase(), stops.get(i).city().trim()))
                .toList();
    }
}
