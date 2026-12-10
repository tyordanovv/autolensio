package com.autolendio.autolendio_analytics.domain.model.transport;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TransportTripTest {

    private static TransportTrip.TripStop stop(String countryCode, String city) {
        // position is overwritten by TransportTrip.create's normalize(), so any value works here.
        return new TransportTrip.TripStop(-1, countryCode, city);
    }

    private static TransportTrip munichViennaSofia() {
        return TransportTrip.create(
                "carrier-1",
                List.of(stop("DE", "Мюнхен"), stop("AT", "Виена"), stop("BG", "София")),
                LocalDate.now().plusDays(5),
                5,
                new BigDecimal("450.00")
        );
    }

    @Test
    void matchesARouteThatSpansMultipleStops() {
        TransportTrip trip = munichViennaSofia();

        assertTrue(trip.matchesRoute("DE", "BG"));
        assertTrue(trip.matchesRoute("AT", "BG"));
        assertTrue(trip.matchesRoute("DE", "AT"));
    }

    @Test
    void doesNotMatchTheReverseDirection() {
        TransportTrip trip = munichViennaSofia();

        assertFalse(trip.matchesRoute("BG", "AT"));
        assertFalse(trip.matchesRoute("BG", "DE"));
    }

    @Test
    void doesNotMatchACountryNotOnTheRoute() {
        TransportTrip trip = munichViennaSofia();

        assertFalse(trip.matchesRoute("DE", "FR"));
        assertFalse(trip.matchesRoute("IT", "BG"));
    }

    @Test
    void matchIsCaseInsensitive() {
        TransportTrip trip = munichViennaSofia();

        assertTrue(trip.matchesRoute("de", "bg"));
    }

    @Test
    void normalizesStopPositionsToListOrderRegardlessOfInput() {
        TransportTrip trip = munichViennaSofia();

        assertEquals(0, trip.getStops().get(0).position());
        assertEquals(1, trip.getStops().get(1).position());
        assertEquals(2, trip.getStops().get(2).position());
    }

    @Test
    void rejectsATripWithFewerThanTwoStops() {
        assertThrows(IllegalArgumentException.class, () -> TransportTrip.create(
                "carrier-1", List.of(stop("DE", "Мюнхен")), LocalDate.now().plusDays(1), 2, null));
    }

    @Test
    void rejectsAnUnsupportedCountryCode() {
        assertThrows(IllegalArgumentException.class, () -> TransportTrip.create(
                "carrier-1", List.of(stop("ZZ", "Nowhere"), stop("BG", "София")),
                LocalDate.now().plusDays(1), 2, null));
    }

    @Test
    void rejectsNegativeFreeSpots() {
        assertThrows(IllegalArgumentException.class, () -> TransportTrip.create(
                "carrier-1", List.of(stop("DE", "Мюнхен"), stop("BG", "София")),
                LocalDate.now().plusDays(1), -1, null));
    }

    @Test
    void rejectsNegativePrice() {
        assertThrows(IllegalArgumentException.class, () -> TransportTrip.create(
                "carrier-1", List.of(stop("DE", "Мюнхен"), stop("BG", "София")),
                LocalDate.now().plusDays(1), 2, new BigDecimal("-10")));
    }

    @Test
    void withFreeSpotsRejectsNegativeValues() {
        TransportTrip trip = munichViennaSofia();

        assertThrows(IllegalArgumentException.class, () -> trip.withFreeSpots(-1));
    }

    @Test
    void isSearchableOnlyWithFreeSpotsAndAFutureOrTodayDeparture() {
        TransportTrip trip = munichViennaSofia();
        LocalDate today = LocalDate.now();

        assertTrue(trip.isSearchable(today));
        assertFalse(trip.withFreeSpots(0).isSearchable(today));
        assertFalse(trip.isSearchable(trip.getDepartureDate().plusDays(1)));
    }
}
