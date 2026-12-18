package com.autolendio.autolendio_analytics.domain.model.transport;

import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad.LoadCar;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TransportLoadTest {

    private static final LocalDate PICKUP_FROM = LocalDate.now().plusDays(10);
    private static final LocalDate PICKUP_TO = PICKUP_FROM.plusDays(2);

    private static TransportLoad.Details details(String from, String to, List<LoadCar> cars) {
        return new TransportLoad.Details(from, "  Мюнхен ", to, "София", PICKUP_FROM, PICKUP_TO,
                cars, new BigDecimal("450"));
    }

    private static TransportLoad.Details details(String from, String to, int carCount, Integer year) {
        return details(from, to, List.of(new LoadCar(" BMW 320d Touring ", year, carCount, true)));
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
        assertEquals(List.of(new LoadCar("BMW 320d Touring", 2019, 1, true)), load.getCars());
        assertEquals(1, load.getCarCount());
        assertTrue(load.isOpen());
        assertNotNull(load.getCreatedAt());
    }

    @Test
    void severalCarLinesKeepTheirOrderAndAddUp() {
        TransportLoad load = TransportLoad.create("dealer-1", details("DE", "BG", List.of(
                new LoadCar("Audi A4 Avant", 2020, 1, true),
                new LoadCar(" VW Golf 8 ", null, 3, true),
                new LoadCar("BMW X5", 2019, 1, false))));

        assertEquals(List.of(
                new LoadCar("Audi A4 Avant", 2020, 1, true),
                new LoadCar("VW Golf 8", null, 3, true),
                new LoadCar("BMW X5", 2019, 1, false)), load.getCars());
        assertEquals(5, load.getCarCount());
    }

    @Test
    void everyCarLineMustSayWhetherItIsDrivable() {
        List<LoadCar> unsaid = List.of(new LoadCar("VW Golf 8", null, 2, true), new LoadCar("BMW X5", 2019, 1, null));

        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d", details("DE", "BG", unsaid)));
        assertThrows(IllegalArgumentException.class, () -> load().edit(details("DE", "BG", unsaid)));
    }

    @Test
    void aLoadSavedBeforeDealersWereAskedCanBeClosedButAnEditMustSay() {
        TransportLoad older = load().toBuilder().id(3L)
                .cars(List.of(new LoadCar("BMW 320d Touring", 2019, 1, null))).build();

        assertFalse(older.close().isOpen());
        assertThrows(IllegalArgumentException.class, () -> older.edit(details("DE", "BG",
                List.of(new LoadCar("BMW 320d Touring", 2019, 1, null)))));
        assertEquals(List.of(new LoadCar("BMW 320d Touring", 2019, 1, false)),
                older.edit(details("DE", "BG", List.of(new LoadCar("BMW 320d Touring", 2019, 1, false)))).getCars());
    }

    @Test
    void twentyCarsInAllIsTheMostOneLoadHolds() {
        List<LoadCar> twenty = List.of(new LoadCar("VW Golf 8", null, 15, true), new LoadCar("VW Passat", null, 5, false));
        List<LoadCar> twentyOne = List.of(new LoadCar("VW Golf 8", null, 15, true), new LoadCar("VW Passat", null, 6, false));

        assertEquals(TransportLoad.MAX_CAR_COUNT, TransportLoad.create("d", details("DE", "BG", twenty)).getCarCount());
        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d", details("DE", "BG", twentyOne)));
    }

    @Test
    void rejectsMissingOrInvalidCarLines() {
        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d", details("DE", "BG", List.of())));
        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d", details("DE", "BG", null)));
        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d",
                details("DE", "BG", Arrays.asList(new LoadCar("Golf", null, 1, true), null))));
        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d",
                details("DE", "BG", List.of(new LoadCar("Golf", null, 1, true), new LoadCar("  ", null, 1, true)))));
        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d",
                details("DE", "BG", List.of(new LoadCar("Golf", null, 1, true), new LoadCar("Passat", null, 0, true)))));
        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d",
                details("DE", "BG", List.of(new LoadCar("x".repeat(TransportLoad.DESCRIPTION_MAX_LENGTH + 1), null, 1, true)))));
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
        List<LoadCar> golf = List.of(new LoadCar("Golf", null, 1, true));

        assertThrows(IllegalArgumentException.class,
                () -> TransportLoad.create("d", details("XX", "BG", 1, null)));
        assertThrows(IllegalArgumentException.class,
                () -> TransportLoad.create("d", details("DE", "BG", 0, null)));
        assertThrows(IllegalArgumentException.class,
                () -> TransportLoad.create("d", details("DE", "BG", TransportLoad.MAX_CAR_COUNT + 1, null)));
        assertThrows(IllegalArgumentException.class,
                () -> TransportLoad.create("d", details("DE", "BG", 1, 1900)));
        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d",
                new TransportLoad.Details("DE", "Мюнхен", "BG", "София", PICKUP_TO, PICKUP_FROM, golf, null)));
        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d",
                new TransportLoad.Details("DE", " ", "BG", "София", PICKUP_FROM, PICKUP_TO, golf, null)));
        assertThrows(IllegalArgumentException.class, () -> TransportLoad.create("d",
                new TransportLoad.Details("DE", "Мюнхен", "BG", "София", PICKUP_FROM, PICKUP_TO, golf,
                        new BigDecimal("-1"))));
    }

    @Test
    void editReplacesTheCars() {
        TransportLoad edited = load().edit(details("DE", "BG", List.of(
                new LoadCar("BMW 320d Touring", 2019, 1, true), new LoadCar("Mini Cooper", 2021, 1, false))));

        assertEquals(2, edited.getCars().size());
        assertEquals(2, edited.getCarCount());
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

    @Test
    void fittingTripsKeepsOnlyTheTripsThatFitSoonestFirst() {
        TransportTrip later = trip(PICKUP_TO, 2).toBuilder().id(1L).build();
        TransportTrip sooner = trip(PICKUP_FROM, 2).toBuilder().id(2L).build();
        TransportTrip sameDayPostedLater = trip(PICKUP_FROM, 2).toBuilder().id(3L).build();
        TransportTrip tooLate = trip(PICKUP_TO.plusDays(1), 2).toBuilder().id(4L).build();
        TransportTrip full = trip(PICKUP_FROM, 0).toBuilder().id(5L).build();
        TransportTrip paused = trip(PICKUP_FROM, 2).withActive(false).toBuilder().id(6L).build();

        List<TransportTrip> fitting = load().fittingTrips(
                List.of(later, tooLate, sameDayPostedLater, full, sooner, paused), LocalDate.now());

        assertEquals(List.of(2L, 3L, 1L), fitting.stream().map(TransportTrip::getId).toList());
    }

    @Test
    void fittingTripsLeavesOutATripThatHasAlreadyLeft() {
        // Departs inside the lead days, but "today" is already past it: it is off the board.
        TransportTrip leftYesterday = trip(PICKUP_FROM.minusDays(1), 2);

        assertTrue(load().fitsTrip(leftYesterday));
        assertEquals(List.of(), load().fittingTrips(List.of(leftYesterday), PICKUP_FROM));
    }

    @Test
    void aClosedOrExpiredLoadHasNoFittingTrips() {
        TransportTrip fits = trip(PICKUP_FROM, 2);

        assertEquals(List.of(), load().close().fittingTrips(List.of(fits), LocalDate.now()));
        assertEquals(List.of(), load().fittingTrips(List.of(fits), PICKUP_TO.plusDays(1)));
    }
}
