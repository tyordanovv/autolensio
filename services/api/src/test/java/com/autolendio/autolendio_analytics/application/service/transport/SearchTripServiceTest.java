package com.autolendio.autolendio_analytics.application.service.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.TripContactView;
import com.autolendio.autolendio_analytics.application.dto.transport.TripSearchQuery;
import com.autolendio.autolendio_analytics.application.dto.transport.TripView;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportContactRevealPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportLoadQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportTripQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchTripServiceTest {

    private static final String CARRIER = "carrier-1";
    private static final String DEALER = "dealer-1";
    private static final LocalDate TODAY = LocalDate.now();

    @Mock private TransportTripQueryPort queryPort;
    @Mock private TransportLoadQueryPort loadQueryPort;
    @Mock private TransportContactRevealPort contactRevealPort;
    @Mock private UserQueryPort userQueryPort;

    @InjectMocks private SearchTripService service;

    private static User carrier() {
        return User.builder()
                .id(new User.UserId(CARRIER))
                .email(new User.Email("carrier@example.com"))
                .phone("0888000000")
                .accountType(User.AccountType.CARRIER)
                .companyName("ТрансАвто ЕООД")
                .companyCity("Пловдив")
                .build();
    }

    private static TransportTrip trip(List<TransportTrip.TripStop> stops, int freeSpots, LocalDate departureDate) {
        return TransportTrip.create(CARRIER, stops, departureDate, freeSpots, null).toBuilder().id(1L).build();
    }

    private static TransportTrip trip(long id, String from, String to, LocalDate departureDate) {
        return trip(List.of(new TransportTrip.TripStop(0, from, "А"), new TransportTrip.TripStop(1, to, "Б")),
                3, departureDate).toBuilder().id(id).build();
    }

    private static TransportLoad load(String dealerId, LocalDate pickupFrom) {
        return TransportLoad.create(dealerId, new TransportLoad.Details("DE", "Мюнхен", "BG", "София",
                        pickupFrom, pickupFrom.plusDays(2), List.of(new TransportLoad.LoadCar("BMW 320d", 2019, 1, true)), null))
                .toBuilder().id(10L).build();
    }

    @Test
    void searchReturnsOnlyRouteMatchingTrips() {
        TransportTrip matching = trip(
                List.of(new TransportTrip.TripStop(0, "DE", "Мюнхен"), new TransportTrip.TripStop(1, "BG", "София")),
                3, TODAY.plusDays(2));
        TransportTrip nonMatching = trip(
                List.of(new TransportTrip.TripStop(0, "FR", "Париж"), new TransportTrip.TripStop(1, "IT", "Рим")),
                3, TODAY.plusDays(2)).toBuilder().id(2L).build();

        when(queryPort.findDepartingOnOrAfter(any())).thenReturn(List.of(matching, nonMatching));
        when(userQueryPort.findByIds(anyCollection())).thenReturn(List.of(carrier()));

        List<TripView> results = service.searchTrips(new TripSearchQuery("DE", "BG", null));

        assertEquals(1, results.size());
        assertEquals(1L, results.getFirst().id());
    }

    @Test
    void searchWithoutARouteListsEveryTripOnTheBoardSoonestFirst() {
        TransportTrip later = trip(1L, "DE", "BG", TODAY.plusDays(6));
        TransportTrip sooner = trip(2L, "FR", "IT", TODAY.plusDays(1));
        TransportTrip paused = trip(3L, "DE", "BG", TODAY.plusDays(2)).withActive(false);

        when(queryPort.findDepartingOnOrAfter(TODAY)).thenReturn(List.of(later, paused, sooner));
        when(userQueryPort.findByIds(anyCollection())).thenReturn(List.of(carrier()));

        List<TripView> results = service.searchTrips(new TripSearchQuery(null, null, null));

        assertEquals(List.of(2L, 1L), results.stream().map(TripView::id).toList());
        assertEquals("ТрансАвто ЕООД", results.getFirst().carrierCompanyName());
    }

    @Test
    void searchByOneCountryMatchesEitherEndOfTheRoute() {
        TransportTrip toBulgaria = trip(1L, "DE", "BG", TODAY.plusDays(1));
        TransportTrip fromBulgaria = trip(2L, "BG", "DE", TODAY.plusDays(1));

        when(queryPort.findDepartingOnOrAfter(any())).thenReturn(List.of(toBulgaria, fromBulgaria));
        when(userQueryPort.findByIds(anyCollection())).thenReturn(List.of(carrier()));

        assertEquals(List.of(1L), service.searchTrips(new TripSearchQuery(null, "BG", null)).stream().map(TripView::id).toList());
        assertEquals(List.of(2L), service.searchTrips(new TripSearchQuery("BG", null, null)).stream().map(TripView::id).toList());
    }

    @Test
    void searchFromAPastDateStartsToday() {
        when(queryPort.findDepartingOnOrAfter(TODAY)).thenReturn(List.of());

        assertTrue(service.searchTrips(new TripSearchQuery("DE", "BG", TODAY.minusDays(5))).isEmpty());
        verify(queryPort).findDepartingOnOrAfter(TODAY);
    }

    @Test
    void searchExcludesTripsWithNoFreeSpots() {
        TransportTrip full = trip(
                List.of(new TransportTrip.TripStop(0, "DE", "Мюнхен"), new TransportTrip.TripStop(1, "BG", "София")),
                0, TODAY.plusDays(2));

        when(queryPort.findDepartingOnOrAfter(any())).thenReturn(List.of(full));

        List<TripView> results = service.searchTrips(new TripSearchQuery("DE", "BG", null));

        assertTrue(results.isEmpty());
        verifyNoInteractions(userQueryPort);
    }

    @Test
    void searchResultsNeverCarryContactDetails() {
        TransportTrip matching = trip(
                List.of(new TransportTrip.TripStop(0, "DE", "Мюнхен"), new TransportTrip.TripStop(1, "BG", "София")),
                3, TODAY.plusDays(2));

        when(queryPort.findDepartingOnOrAfter(any())).thenReturn(List.of(matching));
        when(userQueryPort.findByIds(anyCollection())).thenReturn(List.of(carrier()));

        TripView result = service.searchTrips(new TripSearchQuery("DE", "BG", null)).getFirst();

        assertNull(result.carrierPhone());
        assertNull(result.carrierEmail());
    }

    @Test
    void tripsForALoadAreTheOnesThatFitIt() {
        LocalDate pickup = TODAY.plusDays(4);
        TransportTrip fits = trip(1L, "DE", "BG", pickup);
        TransportTrip wrongWay = trip(2L, "BG", "DE", pickup);
        TransportTrip afterTheWindow = trip(3L, "DE", "BG", pickup.plusDays(3));

        when(loadQueryPort.findById(10L)).thenReturn(Optional.of(load(DEALER, pickup)));
        when(queryPort.findDepartingOnOrAfter(TODAY)).thenReturn(List.of(afterTheWindow, wrongWay, fits));
        when(userQueryPort.findByIds(anyCollection())).thenReturn(List.of(carrier()));

        List<TripView> trips = service.tripsForLoad(10L, DEALER);

        assertEquals(List.of(1L), trips.stream().map(TripView::id).toList());
        assertNull(trips.getFirst().carrierPhone(), "the contact is only revealed on request");
    }

    @Test
    void anotherDealersLoadHasNoTripsToShow() {
        when(loadQueryPort.findById(10L)).thenReturn(Optional.of(load("dealer-2", TODAY.plusDays(4))));

        assertThrows(NotFoundException.class, () -> service.tripsForLoad(10L, DEALER));
        verifyNoInteractions(queryPort);
    }

    @Test
    void aClosedLoadNeedsNoTrips() {
        when(loadQueryPort.findById(10L)).thenReturn(Optional.of(load(DEALER, TODAY.plusDays(4)).close()));

        assertTrue(service.tripsForLoad(10L, DEALER).isEmpty());
        verifyNoInteractions(queryPort);
    }

    @Test
    void revealContactRecordsTheRevealAndReturnsCarrierDetails() {
        TransportTrip trip = trip(
                List.of(new TransportTrip.TripStop(0, "DE", "Мюнхен"), new TransportTrip.TripStop(1, "BG", "София")),
                3, TODAY.plusDays(2));
        when(queryPort.findById(1L)).thenReturn(Optional.of(trip));
        when(userQueryPort.findById(CARRIER)).thenReturn(Optional.of(carrier()));

        TripContactView contact = service.revealContact(1L, DEALER);

        assertEquals("ТрансАвто ЕООД", contact.companyName());
        assertEquals("0888000000", contact.phone());
        verify(contactRevealPort).record(1L, DEALER);
    }

    @Test
    void revealContactOnAMissingTripIs404() {
        when(queryPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.revealContact(99L, DEALER));
        verifyNoInteractions(contactRevealPort);
    }

    @Test
    void revealContactOnATripTakenOffTheBoardIs404() {
        TransportTrip paused = trip(1L, "DE", "BG", TODAY.plusDays(2)).withActive(false);
        TransportTrip full = trip(2L, "DE", "BG", TODAY.plusDays(2)).withFreeSpots(0);
        TransportTrip departed = trip(3L, "DE", "BG", TODAY.minusDays(1));
        when(queryPort.findById(1L)).thenReturn(Optional.of(paused));
        when(queryPort.findById(2L)).thenReturn(Optional.of(full));
        when(queryPort.findById(3L)).thenReturn(Optional.of(departed));

        assertThrows(NotFoundException.class, () -> service.revealContact(1L, DEALER));
        assertThrows(NotFoundException.class, () -> service.revealContact(2L, DEALER));
        assertThrows(NotFoundException.class, () -> service.revealContact(3L, DEALER));
        verifyNoInteractions(contactRevealPort, userQueryPort);
    }
}
