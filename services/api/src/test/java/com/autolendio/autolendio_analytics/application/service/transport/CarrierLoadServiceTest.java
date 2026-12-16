package com.autolendio.autolendio_analytics.application.service.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.LoadContactView;
import com.autolendio.autolendio_analytics.application.dto.transport.LoadView;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportLoadContactRevealPort;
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
class CarrierLoadServiceTest {

    private static final String CARRIER = "carrier-1";
    private static final String DEALER = "dealer-1";
    private static final LocalDate TODAY = LocalDate.now();

    @Mock private TransportLoadQueryPort loadQueryPort;
    @Mock private TransportTripQueryPort tripQueryPort;
    @Mock private TransportLoadContactRevealPort contactRevealPort;
    @Mock private UserQueryPort userQueryPort;

    @InjectMocks private CarrierLoadService service;

    private static User dealer() {
        return User.builder()
                .id(new User.UserId(DEALER))
                .email(new User.Email("dealer@example.com"))
                .firstName("Иван")
                .lastName("Петров")
                .phone("0888111222")
                .accountType(User.AccountType.DEALER)
                .dealershipName("Auto Ivan")
                .dealershipCity("Пловдив")
                .build();
    }

    private static TransportTrip trip(long id, String from, String to, LocalDate departure, int freeSpots) {
        return TransportTrip.create(CARRIER, List.of(
                        new TransportTrip.TripStop(0, from, "А"),
                        new TransportTrip.TripStop(1, to, "Б")),
                        TODAY.plusDays(1), freeSpots, null)
                .toBuilder().id(id).departureDate(departure).build();
    }

    private static TransportLoad load(long id, String from, String to, LocalDate pickupFrom) {
        return TransportLoad.create(DEALER, new TransportLoad.Details(from, "Мюнхен", to, "София",
                        pickupFrom, pickupFrom.plusDays(2), List.of(new TransportLoad.LoadCar("BMW 320d", 2019, 1, false)), null))
                .toBuilder().id(id).build();
    }

    @Test
    void listsOnlyLoadsThatFitAnUpcomingTripWithTheMatchingTripsSoonestFirst() {
        TransportTrip later = trip(2L, "DE", "BG", TODAY.plusDays(6), 3);
        TransportTrip sooner = trip(1L, "DE", "BG", TODAY.plusDays(5), 1);
        when(tripQueryPort.findByCarrierId(CARRIER)).thenReturn(List.of(later, sooner));

        TransportLoad fits = load(10L, "DE", "BG", TODAY.plusDays(6));
        TransportLoad otherRoute = load(11L, "FR", "BG", TODAY.plusDays(6));
        when(loadQueryPort.findOpenWithPickupOnOrAfter(TODAY)).thenReturn(List.of(fits, otherRoute));
        when(userQueryPort.findByIds(List.of(DEALER))).thenReturn(List.of(dealer()));

        List<LoadView> loads = service.loadsOnMyRoutes(CARRIER);

        assertEquals(1, loads.size());
        LoadView view = loads.getFirst();
        assertEquals(10L, view.id());
        assertEquals(List.of(1L, 2L), view.matchingTripIds());
        assertEquals("Auto Ivan", view.dealerName());
        assertEquals("Пловдив", view.dealerCity());
        assertEquals(List.of(new LoadView.CarView("BMW 320d", 2019, 1, false)), view.cars(),
                "carriers see whether each line is drivable");
        assertNull(view.contactRevealCount(), "carriers never see how many others asked");
    }

    @Test
    void ignoresPastAndFullTrips() {
        when(tripQueryPort.findByCarrierId(CARRIER)).thenReturn(List.of(
                trip(1L, "DE", "BG", TODAY.minusDays(1), 3),
                trip(2L, "DE", "BG", TODAY.plusDays(5), 0)));

        assertTrue(service.loadsOnMyRoutes(CARRIER).isEmpty());
        verifyNoInteractions(loadQueryPort, userQueryPort);
    }

    @Test
    void aCarrierWithNoMatchingLoadGetsAnEmptyListWithoutADealerLookup() {
        when(tripQueryPort.findByCarrierId(CARRIER)).thenReturn(List.of(trip(1L, "DE", "BG", TODAY.plusDays(5), 3)));
        when(loadQueryPort.findOpenWithPickupOnOrAfter(TODAY)).thenReturn(List.of(load(10L, "IT", "BG", TODAY.plusDays(5))));

        assertTrue(service.loadsOnMyRoutes(CARRIER).isEmpty());
        verifyNoInteractions(userQueryPort);
    }

    @Test
    void ignoresAPausedTrip() {
        when(tripQueryPort.findByCarrierId(CARRIER)).thenReturn(List.of(
                trip(1L, "DE", "BG", TODAY.plusDays(5), 3).withActive(false)));

        assertTrue(service.loadsOnMyRoutes(CARRIER).isEmpty());
        verifyNoInteractions(loadQueryPort);
    }

    @Test
    void allOpenLoadsListsLoadsOffTheRoutesTooWithNoMatchingTrips() {
        when(tripQueryPort.findByCarrierId(CARRIER)).thenReturn(List.of(trip(1L, "DE", "BG", TODAY.plusDays(5), 3)));
        TransportLoad fits = load(10L, "DE", "BG", TODAY.plusDays(6));
        TransportLoad otherRoute = load(11L, "FR", "BG", TODAY.plusDays(4));
        when(loadQueryPort.findOpenWithPickupOnOrAfter(TODAY)).thenReturn(List.of(fits, otherRoute));
        when(userQueryPort.findByIds(List.of(DEALER))).thenReturn(List.of(dealer()));

        List<LoadView> loads = service.allOpenLoads(CARRIER);

        assertEquals(List.of(11L, 10L), loads.stream().map(LoadView::id).toList(), "soonest pickup first");
        assertEquals(List.of(), loads.get(0).matchingTripIds());
        assertEquals(List.of(1L), loads.get(1).matchingTripIds());
    }

    @Test
    void allOpenLoadsWorksForACarrierWithoutTrips() {
        when(tripQueryPort.findByCarrierId(CARRIER)).thenReturn(List.of());
        when(loadQueryPort.findOpenWithPickupOnOrAfter(TODAY)).thenReturn(List.of(load(10L, "DE", "BG", TODAY.plusDays(6))));
        when(userQueryPort.findByIds(List.of(DEALER))).thenReturn(List.of(dealer()));

        List<LoadView> loads = service.allOpenLoads(CARRIER);

        assertEquals(1, loads.size());
        assertTrue(loads.getFirst().matchingTripIds().isEmpty());
    }

    @Test
    void revealContactRecordsTheRevealAndReturnsTheDealership() {
        when(loadQueryPort.findById(10L)).thenReturn(Optional.of(load(10L, "DE", "BG", TODAY.plusDays(5))));
        when(userQueryPort.findById(DEALER)).thenReturn(Optional.of(dealer()));

        LoadContactView contact = service.revealContact(10L, CARRIER);

        assertEquals("Auto Ivan", contact.dealerName());
        assertEquals("Иван Петров", contact.contactName());
        assertEquals("0888111222", contact.phone());
        assertEquals("dealer@example.com", contact.email());
        verify(contactRevealPort).record(10L, CARRIER);
    }

    @Test
    void revealContactOnAClosedLoadIsNotFound() {
        when(loadQueryPort.findById(10L)).thenReturn(Optional.of(load(10L, "DE", "BG", TODAY.plusDays(5)).close()));

        assertThrows(NotFoundException.class, () -> service.revealContact(10L, CARRIER));
        verifyNoInteractions(contactRevealPort);
    }
}
