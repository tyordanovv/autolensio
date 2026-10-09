package com.autolendio.autolendio_analytics.application.service.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.TripContactView;
import com.autolendio.autolendio_analytics.application.dto.transport.TripSearchQuery;
import com.autolendio.autolendio_analytics.application.dto.transport.TripView;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportContactRevealPort;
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

    @Mock private TransportTripQueryPort queryPort;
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

    @Test
    void searchReturnsOnlyRouteMatchingTrips() {
        TransportTrip matching = trip(
                List.of(new TransportTrip.TripStop(0, "DE", "Мюнхен"), new TransportTrip.TripStop(1, "BG", "София")),
                3, LocalDate.now().plusDays(2));
        TransportTrip nonMatching = trip(
                List.of(new TransportTrip.TripStop(0, "FR", "Париж"), new TransportTrip.TripStop(1, "IT", "Рим")),
                3, LocalDate.now().plusDays(2)).toBuilder().id(2L).build();

        when(queryPort.findDepartingOnOrAfter(any())).thenReturn(List.of(matching, nonMatching));
        when(userQueryPort.findByIds(anyCollection())).thenReturn(List.of(carrier()));

        List<TripView> results = service.searchTrips(new TripSearchQuery("DE", "BG", null));

        assertEquals(1, results.size());
        assertEquals(1L, results.getFirst().id());
    }

    @Test
    void searchExcludesTripsWithNoFreeSpots() {
        TransportTrip full = trip(
                List.of(new TransportTrip.TripStop(0, "DE", "Мюнхен"), new TransportTrip.TripStop(1, "BG", "София")),
                0, LocalDate.now().plusDays(2));

        when(queryPort.findDepartingOnOrAfter(any())).thenReturn(List.of(full));

        List<TripView> results = service.searchTrips(new TripSearchQuery("DE", "BG", null));

        assertTrue(results.isEmpty());
        verifyNoInteractions(userQueryPort);
    }

    @Test
    void searchResultsNeverCarryContactDetails() {
        TransportTrip matching = trip(
                List.of(new TransportTrip.TripStop(0, "DE", "Мюнхен"), new TransportTrip.TripStop(1, "BG", "София")),
                3, LocalDate.now().plusDays(2));

        when(queryPort.findDepartingOnOrAfter(any())).thenReturn(List.of(matching));
        when(userQueryPort.findByIds(anyCollection())).thenReturn(List.of(carrier()));

        TripView result = service.searchTrips(new TripSearchQuery("DE", "BG", null)).getFirst();

        assertNull(result.carrierPhone());
        assertNull(result.carrierEmail());
    }

    @Test
    void revealContactRecordsTheRevealAndReturnsCarrierDetails() {
        TransportTrip trip = trip(
                List.of(new TransportTrip.TripStop(0, "DE", "Мюнхен"), new TransportTrip.TripStop(1, "BG", "София")),
                3, LocalDate.now().plusDays(2));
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
}
