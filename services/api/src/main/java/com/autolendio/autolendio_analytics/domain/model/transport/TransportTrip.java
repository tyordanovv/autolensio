package com.autolendio.autolendio_analytics.domain.model.transport;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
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

    /** The usual two-deck car transporter: what a trip carries when the carrier did not say. */
    public static final int DEFAULT_CAPACITY = 8;
    /** The largest rigs (a truck with a trailer) carry 10 to 12; this leaves room for a pair. */
    public static final int MAX_CAPACITY = 20;
    /** How every list of trips is ordered: soonest departure first, then the one posted first. */
    public static final Comparator<TransportTrip> SOONEST_FIRST = Comparator
            .comparing(TransportTrip::getDepartureDate)
            .thenComparing(TransportTrip::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    Long id;
    /** The carrier (a CARRIER-account user id) who posted this trip. */
    String carrierId;
    /** Ordered position 0..n-1: position 0 is the origin, the last is the final destination. */
    List<TripStop> stops;
    LocalDate departureDate;
    int freeSpots;
    /** Cars the transporter carries in all; {@code freeSpots} never exceeds it. */
    int capacity;
    /**
     * False while the carrier has paused the trip: it stays theirs, but matches no loads and is
     * left out of dealer search ({@link #isSearchable}).
     */
    boolean active;
    /** Null means the carrier did not state a price ("по договаряне" / negotiable in the UI). */
    BigDecimal pricePerCar;
    Instant createdAt;
    Instant updatedAt;

    public record TripStop(int position, String countryCode, String city) {}

    /** A trip whose truck size was not given: {@link #DEFAULT_CAPACITY}, or its free spots if more. */
    public static TransportTrip create(String carrierId, List<TripStop> stops, LocalDate departureDate,
                                        int freeSpots, BigDecimal pricePerCar) {
        return create(carrierId, stops, departureDate, freeSpots, null, pricePerCar);
    }

    /**
     * @param capacity the transporter's size; null when the client did not send one (an app from
     *                 before V46), which means {@link #DEFAULT_CAPACITY} or the free spots if more
     */
    public static TransportTrip create(String carrierId, List<TripStop> stops, LocalDate departureDate,
                                        int freeSpots, Integer capacity, BigDecimal pricePerCar) {
        int resolvedCapacity = capacity != null ? capacity : Math.max(DEFAULT_CAPACITY, freeSpots);
        validate(stops, departureDate, freeSpots, resolvedCapacity, pricePerCar);

        Instant now = Instant.now();
        return TransportTrip.builder()
                .carrierId(carrierId)
                .stops(normalize(stops))
                .departureDate(departureDate)
                .freeSpots(freeSpots)
                .capacity(resolvedCapacity)
                .active(true)
                .pricePerCar(pricePerCar)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    /** An edit that leaves the truck size as it was (grown to the free spots if they are more). */
    public TransportTrip edit(List<TripStop> stops, LocalDate departureDate, int freeSpots, BigDecimal pricePerCar) {
        return edit(stops, departureDate, freeSpots, null, pricePerCar);
    }

    /** {@code capacity} null keeps the current one, grown to {@code freeSpots} if that is more. Keeps {@link #active}. */
    public TransportTrip edit(List<TripStop> stops, LocalDate departureDate, int freeSpots, Integer capacity,
                              BigDecimal pricePerCar) {
        int resolvedCapacity = capacity != null ? capacity : Math.max(this.capacity, freeSpots);
        validate(stops, departureDate, freeSpots, resolvedCapacity, pricePerCar);

        return toBuilder()
                .stops(normalize(stops))
                .departureDate(departureDate)
                .freeSpots(freeSpots)
                .capacity(resolvedCapacity)
                .pricePerCar(pricePerCar)
                .updatedAt(Instant.now())
                .build();
    }

    /** The one-tap +/- action in "Моите курсове" — deliberately its own, narrower operation. */
    public TransportTrip withFreeSpots(int freeSpots) {
        if (freeSpots < 0) {
            throw new IllegalArgumentException("Free spots cannot be negative");
        }
        if (freeSpots > capacity) {
            throw new IllegalArgumentException("Free spots cannot exceed the transporter's " + capacity + " places");
        }
        return toBuilder()
                .freeSpots(freeSpots)
                .updatedAt(Instant.now())
                .build();
    }

    /** "Активен" on the trip card: pausing keeps every detail, it only takes the trip off the board. */
    public TransportTrip withActive(boolean active) {
        if (this.active == active) {
            return this;
        }
        return toBuilder()
                .active(active)
                .updatedAt(Instant.now())
                .build();
    }

    /**
     * True when this trip's route carries a car from {@code fromCountry} to {@code toCountry} —
     * i.e. some stop at {@code fromCountry} is followed, later in the route, by a stop at
     * {@code toCountry}. This is the groupage rule: a carrier that picks up along the way
     * matches a search even when neither country is the trip's absolute origin/destination.
     * A null country means any: {@code (null, "BG")} is every trip that drops off in Bulgaria
     * (a stop after the first), {@code ("DE", null)} every trip that picks up in Germany (a stop
     * before the last), {@code (null, null)} every trip. Stop count per trip is tiny (a handful),
     * so the naive O(n²) pair scan is simpler than it's worth optimizing.
     */
    public boolean matchesRoute(String fromCountry, String toCountry) {
        for (int i = 0; i < stops.size() - 1; i++) {
            if (fromCountry != null && !stops.get(i).countryCode().equalsIgnoreCase(fromCountry)) {
                continue;
            }
            for (int j = i + 1; j < stops.size(); j++) {
                if (toCountry == null || stops.get(j).countryCode().equalsIgnoreCase(toCountry)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Active, a free spot left and not yet departed: dealer search and load matching both start here. */
    public boolean isSearchable(LocalDate today) {
        return active && freeSpots > 0 && !departureDate.isBefore(today);
    }

    private static void validate(List<TripStop> stops, LocalDate departureDate, int freeSpots, int capacity,
                                 BigDecimal pricePerCar) {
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
        if (capacity < 1 || capacity > MAX_CAPACITY) {
            throw new IllegalArgumentException("A transporter carries between 1 and " + MAX_CAPACITY + " cars");
        }
        if (freeSpots > capacity) {
            throw new IllegalArgumentException("Free spots cannot exceed the transporter's " + capacity + " places");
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
