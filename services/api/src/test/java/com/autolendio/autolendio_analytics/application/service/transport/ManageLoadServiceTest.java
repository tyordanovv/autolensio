package com.autolendio.autolendio_analytics.application.service.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.LoadView;
import com.autolendio.autolendio_analytics.application.dto.transport.SaveLoadCommand;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportLoadCommandPort;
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
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ManageLoadServiceTest {

    private static final String DEALER = "dealer-1";
    private static final LocalDate PICKUP = LocalDate.now().plusDays(4);

    @Mock private TransportLoadQueryPort queryPort;
    @Mock private TransportLoadCommandPort commandPort;
    @Mock private TransportLoadContactRevealPort contactRevealPort;
    @Mock private UserQueryPort userQueryPort;
    @Mock private TransportTripQueryPort tripQueryPort;

    @InjectMocks private ManageLoadService service;

    private static TransportTrip trip(long id, LocalDate departure) {
        return TransportTrip.create("carrier-1", List.of(
                        new TransportTrip.TripStop(0, "DE", "Мюнхен"), new TransportTrip.TripStop(1, "BG", "София")),
                        departure, 3, null)
                .toBuilder().id(id).build();
    }

    private static SaveLoadCommand command(String dealerId) {
        return new SaveLoadCommand(dealerId, "DE", "Мюнхен", "BG", "София", PICKUP, PICKUP.plusDays(2),
                List.of(new SaveLoadCommand.CarInput("BMW 320d", 2019, 2, true)), null);
    }

    private static TransportLoad load(long id, LocalDate pickupFrom) {
        return TransportLoad.create(DEALER, new TransportLoad.Details("DE", "Мюнхен", "BG", "София",
                        pickupFrom, pickupFrom.plusDays(2), List.of(new TransportLoad.LoadCar("BMW 320d", 2019, 1, true)), null))
                .toBuilder().id(id).build();
    }

    private static User dealer(String dealershipName) {
        return User.builder()
                .id(new User.UserId(DEALER))
                .email(new User.Email("dealer@example.com"))
                .firstName("Иван")
                .lastName("Петров")
                .accountType(User.AccountType.DEALER)
                .dealershipName(dealershipName)
                .build();
    }

    @Test
    void createSavesTheLoadForTheCallingDealer() {
        when(commandPort.save(any())).thenAnswer(inv -> ((TransportLoad) inv.getArgument(0)).toBuilder().id(5L).build());
        when(userQueryPort.findById(DEALER)).thenReturn(Optional.of(dealer("Auto Ivan")));

        LoadView view = service.createLoad(command(DEALER));

        assertEquals(5L, view.id());
        assertEquals(2, view.carCount());
        assertEquals(0L, view.contactRevealCount());
        assertTrue(view.open());
        assertEquals("Auto Ivan", view.dealerName());
    }

    @Test
    void createKeepsEveryCarLineInOrderAndCountsAllTheCars() {
        when(commandPort.save(any())).thenAnswer(inv -> ((TransportLoad) inv.getArgument(0)).toBuilder().id(6L).build());
        when(userQueryPort.findById(DEALER)).thenReturn(Optional.of(dealer("Auto Ivan")));
        SaveLoadCommand fromAnAuction = new SaveLoadCommand(DEALER, "DE", "Мюнхен", "BG", "София", PICKUP, PICKUP.plusDays(2),
                List.of(new SaveLoadCommand.CarInput(" Audi A4 Avant ", 2020, 1, true),
                        new SaveLoadCommand.CarInput("VW Golf 8", null, 3, false)),
                null);

        LoadView view = service.createLoad(fromAnAuction);

        assertEquals(List.of(new LoadView.CarView("Audi A4 Avant", 2020, 1, true), new LoadView.CarView("VW Golf 8", null, 3, false)),
                view.cars());
        assertEquals(4, view.carCount());
    }

    @Test
    void aCarLineThatDoesNotSayWhetherItIsDrivableIsRejectedBeforeAnythingIsSaved() {
        SaveLoadCommand unsaid = new SaveLoadCommand(DEALER, "DE", "Мюнхен", "BG", "София", PICKUP, PICKUP.plusDays(2),
                List.of(new SaveLoadCommand.CarInput("VW Golf 8", null, 1, null)), null);

        assertThrows(IllegalArgumentException.class, () -> service.createLoad(unsaid));
        verifyNoInteractions(commandPort);
    }

    @Test
    void createWithoutCarsIsRejectedBeforeAnythingIsSaved() {
        SaveLoadCommand noCars = new SaveLoadCommand(DEALER, "DE", "Мюнхен", "BG", "София", PICKUP, PICKUP.plusDays(2),
                List.of(), null);

        assertThrows(IllegalArgumentException.class, () -> service.createLoad(noCars));
        verifyNoInteractions(commandPort);
    }

    @Test
    void listsOpenLoadsFirstWithTheirRevealCounts() {
        TransportLoad closed = load(1L, PICKUP).close();
        TransportLoad later = load(2L, PICKUP.plusDays(3));
        TransportLoad sooner = load(3L, PICKUP);
        when(queryPort.findByDealerId(DEALER)).thenReturn(List.of(closed, later, sooner));
        when(contactRevealPort.countByLoadIds(List.of(3L, 2L, 1L))).thenReturn(Map.of(2L, 4L));
        when(userQueryPort.findById(DEALER)).thenReturn(Optional.of(dealer(" ")));

        List<LoadView> views = service.listMyLoads(DEALER);

        assertEquals(List.of(3L, 2L, 1L), views.stream().map(LoadView::id).toList());
        assertEquals(4L, views.get(1).contactRevealCount());
        assertEquals(0L, views.get(0).contactRevealCount());
        assertEquals("Иван Петров", views.getFirst().dealerName(), "a dealer without a dealership name shows their own");
    }

    @Test
    void listsTheCarriersTripsThatFitEachOpenLoad() {
        TransportLoad open = load(1L, PICKUP);
        TransportLoad closed = load(2L, PICKUP).close();
        when(queryPort.findByDealerId(DEALER)).thenReturn(List.of(open, closed));
        when(tripQueryPort.findDepartingOnOrAfter(LocalDate.now()))
                .thenReturn(List.of(trip(8L, PICKUP.plusDays(1)), trip(7L, PICKUP), trip(9L, PICKUP.plusDays(9))));

        List<LoadView> views = service.listMyLoads(DEALER);

        assertEquals(List.of(7L, 8L), views.get(0).matchingTripIds(), "soonest first, the one leaving too late left out");
        assertEquals(List.of(), views.get(1).matchingTripIds(), "a closed load needs no trip");
    }

    @Test
    void looksForNoTripsWhenNoLoadCanStillBeCarried() {
        when(queryPort.findByDealerId(DEALER)).thenReturn(List.of(load(1L, PICKUP).close()));

        service.listMyLoads(DEALER);

        verifyNoInteractions(tripQueryPort);
    }

    @Test
    void anotherDealersLoadIsNotFoundAndCannotBeChanged() {
        when(queryPort.findById(1L)).thenReturn(Optional.of(load(1L, PICKUP)));

        assertThrows(NotFoundException.class, () -> service.updateLoad(1L, command("dealer-2")));
        assertThrows(NotFoundException.class, () -> service.closeLoad(1L, "dealer-2"));
        assertThrows(NotFoundException.class, () -> service.deleteLoad(1L, "dealer-2"));
        verifyNoInteractions(commandPort);
    }

    @Test
    void aMissingLoadIsNotFound() {
        when(queryPort.findById(9L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.deleteLoad(9L, DEALER));
        verify(commandPort, never()).deleteById(any());
    }

    @Test
    void closeKeepsTheLoadButMarksItClosed() {
        when(queryPort.findById(1L)).thenReturn(Optional.of(load(1L, PICKUP)));
        when(commandPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(contactRevealPort.countByLoadId(1L)).thenReturn(3L);
        when(userQueryPort.findById(DEALER)).thenReturn(Optional.of(dealer("Auto Ivan")));

        LoadView view = service.closeLoad(1L, DEALER);

        assertFalse(view.open());
        assertNotNull(view.closedAt());
        assertEquals(3L, view.contactRevealCount());
    }
}
