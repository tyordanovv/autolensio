package com.autolendio.autolendio_analytics.domain.model.transport;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TransportLoadTest {

    private static final LocalDate PICKUP_FROM = LocalDate.now().plusDays(10);
    private static final LocalDate PICKUP_TO = PICKUP_FROM.plusDays(2);

    private static TransportLoad.Details details(String from, String to, int carCount, Integer year) {
        return new TransportLoad.Details(from, "  Мюнхен ", to, "София", PICKUP_FROM, PICKUP_TO,
                " BMW 320d Touring ", year, carCount, new BigDecimal("450"));
    }

    private static TransportLoad load() {
        return TransportLoad.create("dealer-1", details("de", "bg", 1, 2019));
    }

    /** Rotterdam → Munich → Sofia, so a DE → BG load sits on it as a groupage pickup. */
    private static TransportTrip trip(LocalDate departure, int freeSpots) {
        return TransportTrip.create("carrier-1", List.of(
                        new TransportTrip.TripStop(0, "NL", "Ротердам"),
                        new TransportTrip.TripStop(1, "DE", "Мюнхен"),
                        new TransportTrip.TripStop(2, "BG", "София")),
                        PICKUP_FROM, freeSpots, null)
                .toBuilder().id(7L).departureDate(departure).build();
    }

    @Test
    void createNormalisesCountriesAndText() {
        TransportLoad load = load();

        assertEquals("DE", load.getFromCountry());
        assertEquals("BG", load.getToCountry());
        assertEquals("Мюнхен", load.getFromCity());
        assertEquals("BMW 320d Touring", load.getCarDescription());
        assertTrue(load.isOpen());
        assertNotNull(load.getCreatedAt());
    }

    @Test
    void fitsTripLeavingWithinTheLeadDaysBeforePickup() {
        TransportLoad load = load();

        assertTrue(load.fitsTrip(trip(PICKUP_FROM.minusDays(TransportLoad.PICKUP_LEAD_DAYS), 2)));
        assertTrue(load.fitsTrip(trip(PICKUP_FROM, 2)));
        assertTrue(load.fitsTrip(trip(PICKUP_TO, 2)));
    }

    @Test
    void doesNotFitTripLeavingTooEarlyOrAfterTheWindow() {
        TransportLoad load = load();

        assertFalse(load.fitsTrip(trip(PICKUP_FROM.minusDays(TransportLoad.PICKUP_LEAD_DAYS + 1), 2)));
        assertFalse(load.fitsTrip(trip(PICKUP_TO.plusDays(1), 2)));
    }

    @Test
    void doesNotFitAFullTrip() {
        assertFalse(load().fitsTrip(trip(PICKUP_FROM, 0)));
    }

    @Test
    void doesNotFitAPausedTrip() {
        assertFalse(load().fitsTrip(trip(PICKUP_FROM, 3).withActive(false)));
    }

    @Test
    void doesNotFitATripGoingTheOtherWay() {
        TransportLoad backwards = TransportLoad.create("dealer-1", details("BG", "DE", 1, null));

        assertFalse(backwards.fitsTrip(trip(PICKUP_FROM, 2)));
    }

    @Test
    void doesNotFitATripMissingACountry() {
        TransportLoad toItaly = TransportLoad.create("dealer-1", details("DE", "IT", 1, null));

        assertFalse(toItaly.fitsTrip(trip(PICKUP_FROM, 2)));
    }

    @Test
    void rejectsInvalidDetails() {
        assertThrows(IllegalArgumentException.class,
                () -> TransportLoad.create("d", details("XX", "BG", 1, null)));
        assertThrows(IllegalArgumentException.class,
                () -> TransportLoad.create("d", details("DE", "BG", 0, null)));
        assertThrows(IllegalArgumentException.class,
                () -> TransportLoad.create("d", details("DE", "BG", TransportLoad.MAX_CAR_COUNT + 1, null)));
        assertThrows(IllegalArgumentException.class,
                () -> TransportLoad.create("d", details("DE", "BG", 1, 1900)));
        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d",
                new TransportLoad.Details("DE", "Мюнхен", "BG", "София", PICKUP_TO, PICKUP_FROM,
                        "Golf", null, 1, null)));
        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d",
                new TransportLoad.Details("DE", " ", "BG", "София", PICKUP_FROM, PICKUP_TO,
                        "Golf", null, 1, null)));
        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d",
                new TransportLoad.Details("DE", "Мюнхен", "BG", "София", PICKUP_FROM, PICKUP_TO,
                        "Golf", null, 1, new BigDecimal("-1"))));
    }

    @Test
    void closeHidesTheLoadAndKeepsTheFirstCloseTime() {
        TransportLoad closed = load().close();

        assertFalse(closed.isOpen());
        assertFalse(closed.isAvailable(LocalDate.now()));
        assertSame(closed, closed.close());
    }

    @Test
    void aClosedLoadCannotBeEdited() {
        TransportLoad closed = load().close();

        assertThrows(IllegalArgumentException.class, () -> closed.edit(details("DE", "BG", 2, null)));
    }

    @Test
    void isAvailableUntilTheLastPickupDay() {
        TransportLoad load = load();

        assertTrue(load.isAvailable(PICKUP_TO));
        assertFalse(load.isAvailable(PICKUP_TO.plusDays(1)));
    }
}
