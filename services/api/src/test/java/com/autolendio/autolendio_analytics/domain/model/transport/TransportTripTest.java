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
    void aMissingCountryMatchesAnyStopOnThatSideOfTheRoute() {
        TransportTrip trip = munichViennaSofia();

        assertTrue(trip.matchesRoute(null, null), "no route given: every trip");
        assertTrue(trip.matchesRoute(null, "BG"), "drops off in Bulgaria");
        assertTrue(trip.matchesRoute(null, "AT"), "drops off along the way");
        assertFalse(trip.matchesRoute(null, "DE"), "Germany is only where it starts");
        assertTrue(trip.matchesRoute("AT", null), "picks up along the way");
        assertFalse(trip.matchesRoute("BG", null), "Bulgaria is only where it ends");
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
    void isSearchableOnlyWhenActiveWithFreeSpotsAndAFutureOrTodayDeparture() {
        TransportTrip trip = munichViennaSofia();
        LocalDate today = LocalDate.now();

        assertTrue(trip.isSearchable(today));
        assertFalse(trip.withFreeSpots(0).isSearchable(today));
        assertFalse(trip.isSearchable(trip.getDepartureDate().plusDays(1)));
        assertFalse(trip.withActive(false).isSearchable(today));
        assertTrue(trip.withActive(false).withActive(true).isSearchable(today));
    }

    @Test
    void aNewTripIsActiveWithTheUsualTransporterUnlessToldOtherwise() {
        TransportTrip trip = munichViennaSofia();

        assertTrue(trip.isActive());
        assertEquals(TransportTrip.DEFAULT_CAPACITY, trip.getCapacity());
        assertEquals(10, create(10, null).getCapacity(), "more free spots than 8 means a bigger truck");
        assertEquals(12, create(3, 12).getCapacity());
    }

    @Test
    void rejectsACapacityOutOfRangeOrSmallerThanTheFreeSpots() {
        assertThrows(IllegalArgumentException.class, () -> create(0, 0));
        assertThrows(IllegalArgumentException.class, () -> create(2, TransportTrip.MAX_CAPACITY + 1));
        assertThrows(IllegalArgumentException.class, () -> create(9, 8));
    }

    @Test
    void freeSpotsCannotExceedTheCapacity() {
        TransportTrip trip = create(3, 8);

        assertEquals(8, trip.withFreeSpots(8).getFreeSpots());
        assertThrows(IllegalArgumentException.class, () -> trip.withFreeSpots(9));
    }

    @Test
    void anEditWithoutACapacityKeepsItAndGrowsItToTheFreeSpots() {
        TransportTrip trip = create(3, 10);
        List<TransportTrip.TripStop> stops = trip.getStops();

        assertEquals(10, trip.edit(stops, trip.getDepartureDate(), 4, null).getCapacity());
        assertEquals(12, trip.edit(stops, trip.getDepartureDate(), 12, null).getCapacity());
        assertEquals(6, trip.edit(stops, trip.getDepartureDate(), 4, 6, null).getCapacity());
    }

    @Test
    void anEditKeepsAPausedTripPaused() {
        TransportTrip paused = munichViennaSofia().withActive(false);

        assertFalse(paused.edit(paused.getStops(), paused.getDepartureDate(), 2, null).isActive());
    }

    private static TransportTrip create(int freeSpots, Integer capacity) {
        return TransportTrip.create("carrier-1", List.of(stop("DE", "Мюнхен"), stop("BG", "София")),
                LocalDate.now().plusDays(1), freeSpots, capacity, null);
    }
}
