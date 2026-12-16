package com.autolendio.autolendio_analytics.domain.model.transport;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A load ("товар"): a car, or several of the same, that a dealer wants moved from one city to
 * another, to be picked up within a window of days. Carriers see the open loads that fit one of
 * their trips ({@link #fitsTrip}) and call the dealer; nothing is booked here.
 */
@Value
@Builder(toBuilder = true)
public class TransportLoad {

    /**
     * How many days before the first pickup day a trip may leave and still fit. A trip has one
     * date, its departure from the first stop; the pickup may be at a later stop, days into the
     * route (Rotterdam on Friday, Munich on Sunday). Three days covers a Western Europe to
     * Balkans run without matching trips that leave a week early.
     */
    public static final int PICKUP_LEAD_DAYS = 3;
    public static final int MAX_CAR_COUNT = 20;
    public static final int DESCRIPTION_MAX_LENGTH = 120;
    public static final int CITY_MAX_LENGTH = 100;

    Long id;
    /** The dealer (a DEALER-account user id) who posted this load. */
    String dealerId;
    String fromCountry;
    String fromCity;
    String toCountry;
    String toCity;
    LocalDate pickupFrom;
    LocalDate pickupTo;
    /** Free text as the dealer writes it: "BMW 320d Touring". */
    String carDescription;
    /** Null when the dealer left it out. */
    Integer carYear;
    int carCount;
    /** What the dealer offers per car; null means no price stated (carriers make an offer). */
    BigDecimal pricePerCar;
    /** Set once the dealer found transport; a closed load is hidden from carriers. */
    Instant closedAt;
    Instant createdAt;
    Instant updatedAt;

    public record Details(String fromCountry, String fromCity, String toCountry, String toCity,
                          LocalDate pickupFrom, LocalDate pickupTo, String carDescription,
                          Integer carYear, int carCount, BigDecimal pricePerCar) {}

    public static TransportLoad create(String dealerId, Details details) {
        validate(details);
        Instant now = Instant.now();
        return apply(TransportLoad.builder().dealerId(dealerId).createdAt(now), details)
                .updatedAt(now)
                .build();
    }

    public TransportLoad edit(Details details) {
        if (!isOpen()) {
            // IllegalArgumentException, so the API answers 400 like any other invalid edit.
            throw new IllegalArgumentException("A closed load cannot be edited");
        }
        validate(details);
        return apply(toBuilder(), details).updatedAt(Instant.now()).build();
    }

    /** "Намерих превоз": the dealer is done; carriers stop seeing it. Closing twice keeps the first time. */
    public TransportLoad close() {
        if (!isOpen()) {
            return this;
        }
        Instant now = Instant.now();
        return toBuilder().closedAt(now).updatedAt(now).build();
    }

    public boolean isOpen() {
        return closedAt == null;
    }

    /** Open and its pickup window not yet over: the loads a carrier can still act on. */
    public boolean isAvailable(LocalDate today) {
        return isOpen() && !pickupTo.isBefore(today);
    }

    /**
     * True when {@code trip} can carry this load: its route passes the pickup country before the
     * delivery country (the same groupage rule a dealer's trip search uses, by country, not city),
     * it is active (not paused) with a free spot, and it leaves between {@link #PICKUP_LEAD_DAYS} days before the
     * first pickup day and the last one.
     */
    public boolean fitsTrip(TransportTrip trip) {
        if (!trip.isActive() || trip.getFreeSpots() <= 0 || !trip.matchesRoute(fromCountry, toCountry)) {
            return false;
        }
        LocalDate departure = trip.getDepartureDate();
        return !departure.isBefore(pickupFrom.minusDays(PICKUP_LEAD_DAYS)) && !departure.isAfter(pickupTo);
    }

    private static TransportLoadBuilder apply(TransportLoadBuilder builder, Details d) {
        return builder
                .fromCountry(d.fromCountry().toUpperCase())
                .fromCity(d.fromCity().trim())
                .toCountry(d.toCountry().toUpperCase())
                .toCity(d.toCity().trim())
                .pickupFrom(d.pickupFrom())
                .pickupTo(d.pickupTo())
                .carDescription(d.carDescription().trim())
                .carYear(d.carYear())
                .carCount(d.carCount())
                .pricePerCar(d.pricePerCar());
    }

    private static void validate(Details d) {
        if (d == null) {
            throw new IllegalArgumentException("Load details are required");
        }
        for (String country : new String[]{d.fromCountry(), d.toCountry()}) {
            if (country == null || !SupportedCountries.isSupported(country)) {
                throw new IllegalArgumentException("Unsupported country code: " + country);
            }
        }
        requireText(d.fromCity(), CITY_MAX_LENGTH, "pickup city");
        requireText(d.toCity(), CITY_MAX_LENGTH, "delivery city");
        requireText(d.carDescription(), DESCRIPTION_MAX_LENGTH, "car description");
        if (d.pickupFrom() == null || d.pickupTo() == null) {
            throw new IllegalArgumentException("The pickup window needs a first and a last day");
        }
        if (d.pickupTo().isBefore(d.pickupFrom())) {
            throw new IllegalArgumentException("The pickup window ends before it starts");
        }
        if (d.carCount() < 1 || d.carCount() > MAX_CAR_COUNT) {
            throw new IllegalArgumentException("Car count must be between 1 and " + MAX_CAR_COUNT);
        }
        if (d.carYear() != null && (d.carYear() < 1950 || d.carYear() > LocalDate.now().getYear() + 1)) {
            throw new IllegalArgumentException("Unlikely car year: " + d.carYear());
        }
        if (d.pricePerCar() != null && d.pricePerCar().signum() < 0) {
            throw new IllegalArgumentException("Price per car cannot be negative");
        }
    }

    private static void requireText(String value, int maxLength, String what) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("The " + what + " is required");
        }
        if (value.trim().length() > maxLength) {
            throw new IllegalArgumentException("The " + what + " is longer than " + maxLength + " characters");
        }
    }
}
