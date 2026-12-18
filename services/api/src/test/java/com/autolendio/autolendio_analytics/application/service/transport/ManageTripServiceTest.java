package com.autolendio.autolendio_analytics.application.service.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.SaveTripCommand;
import com.autolendio.autolendio_analytics.application.dto.transport.TripView;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportContactRevealPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportTripCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.transport.TransportTripQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ManageTripServiceTest {

    private static final String CARRIER = "carrier-1";
    private static final String OTHER_CARRIER = "carrier-2";

    @Mock private TransportTripQueryPort queryPort;
    @Mock private TransportTripCommandPort commandPort;
    @Mock private TransportContactRevealPort contactRevealPort;
    @Mock private UserQueryPort userQueryPort;

    @InjectMocks private ManageTripService service;

    private static User carrier(String id) {
        return User.builder()
                .id(new User.UserId(id))
                .email(new User.Email("carrier@example.com"))
                .phone("0888000000")
                .accountType(User.AccountType.CARRIER)
                .companyName("ТрансАвто ЕООД")
                .companyCity("Пловдив")
                .carrierVerified(true)
                .build();
    }

    private static TransportTrip trip(Long id, String carrierId) {
        return TransportTrip.create(carrierId,
                        List.of(new TransportTrip.TripStop(0, "DE", "Мюнхен"), new TransportTrip.TripStop(1, "BG", "София")),
                        LocalDate.now().plusDays(3), 5, new BigDecimal("450"))
                .toBuilder().id(id).build();
    }

    private static SaveTripCommand command(String carrierId) {
        return new SaveTripCommand(carrierId,
                List.of(new SaveTripCommand.TripStopInput("DE", "Мюнхен"), new SaveTripCommand.TripStopInput("BG", "София")),
                LocalDate.now().plusDays(3), 5, 8, new BigDecimal("450"));
    }

    @Test
    void createTripSavesUnderTheCallingCarrier() {
        when(commandPort.save(org.mockito.ArgumentMatchers.any())).thenAnswer(inv -> {
            TransportTrip t = inv.getArgument(0);
            return t.toBuilder().id(1L).build();
        });
        when(userQueryPort.findById(CARRIER)).thenReturn(Optional.of(carrier(CARRIER)));

        TripView view = service.createTrip(command(CARRIER));

        ArgumentCaptor<TransportTrip> saved = ArgumentCaptor.forClass(TransportTrip.class);
        verify(commandPort).save(saved.capture());
        assertEquals(CARRIER, saved.getValue().getCarrierId());
        assertEquals(1L, view.id());
        assertEquals("ТрансАвто ЕООД", view.carrierCompanyName());
        // Search/list results never carry contact details without an explicit reveal.
        assertNull(view.carrierPhone());
    }

    @Test
    void updateTripAnswersAnotherCarriersTripLikeAMissingOne() {
        when(queryPort.findById(5L)).thenReturn(Optional.of(trip(5L, OTHER_CARRIER)));
        when(queryPort.findById(6L)).thenReturn(Optional.empty());

        NotFoundException foreign = assertThrows(NotFoundException.class,
                () -> service.updateTrip(5L, command(CARRIER)));
        NotFoundException missing = assertThrows(NotFoundException.class,
                () -> service.updateTrip(6L, command(CARRIER)));

        assertEquals(missing.getMessage().replace("6", "5"), foreign.getMessage());
        verify(commandPort, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void deleteTripRejectsAnotherCarriersTrip() {
        when(queryPort.findById(5L)).thenReturn(Optional.of(trip(5L, OTHER_CARRIER)));

        assertThrows(NotFoundException.class, () -> service.deleteTrip(5L, CARRIER));
        verify(commandPort, never()).deleteById(anyLong());
    }

    @Test
    void deleteTripOfAMissingTripIs404() {
        when(queryPort.findById(5L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.deleteTrip(5L, CARRIER));
    }

    @Test
    void updateFreeSpotsAppliesToTheOwnedTrip() {
        TransportTrip existing = trip(5L, CARRIER);
        when(queryPort.findById(5L)).thenReturn(Optional.of(existing));
        when(commandPort.save(org.mockito.ArgumentMatchers.any())).thenAnswer(inv -> inv.getArgument(0));
        when(userQueryPort.findById(CARRIER)).thenReturn(Optional.of(carrier(CARRIER)));
        when(contactRevealPort.countByTripId(5L)).thenReturn(2L);

        TripView view = service.updateFreeSpots(5L, CARRIER, 1);

        ArgumentCaptor<TransportTrip> saved = ArgumentCaptor.forClass(TransportTrip.class);
        verify(commandPort).save(saved.capture());
        assertEquals(1, saved.getValue().getFreeSpots());
        assertEquals(2L, view.contactRevealCount());
    }

    @Test
    void setActivePausesTheOwnedTripAndKeepsEverythingElse() {
        TransportTrip existing = trip(5L, CARRIER);
        when(queryPort.findById(5L)).thenReturn(Optional.of(existing));
        when(commandPort.save(org.mockito.ArgumentMatchers.any())).thenAnswer(inv -> inv.getArgument(0));
        when(userQueryPort.findById(CARRIER)).thenReturn(Optional.of(carrier(CARRIER)));

        TripView view = service.setActive(5L, CARRIER, false);

        ArgumentCaptor<TransportTrip> saved = ArgumentCaptor.forClass(TransportTrip.class);
        verify(commandPort).save(saved.capture());
        assertFalse(saved.getValue().isActive());
        assertEquals(existing.getFreeSpots(), saved.getValue().getFreeSpots());
        assertFalse(view.active());
    }

    @Test
    void setActiveRejectsAnotherCarriersTrip() {
        when(queryPort.findById(5L)).thenReturn(Optional.of(trip(5L, OTHER_CARRIER)));

        assertThrows(NotFoundException.class, () -> service.setActive(5L, CARRIER, false));
        verify(commandPort, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void listMyTripsSortsBySoonestDepartureAndBatchesRevealCounts() {
        TransportTrip later = trip(1L, CARRIER).toBuilder().departureDate(LocalDate.now().plusDays(10)).build();
        TransportTrip sooner = trip(2L, CARRIER).toBuilder().departureDate(LocalDate.now().plusDays(1)).build();
        when(queryPort.findByCarrierId(CARRIER)).thenReturn(List.of(later, sooner));
        when(contactRevealPort.countByTripIds(anyCollection())).thenReturn(Map.of(1L, 3L, 2L, 0L));
        when(userQueryPort.findById(CARRIER)).thenReturn(Optional.of(carrier(CARRIER)));

        List<TripView> views = service.listMyTrips(CARRIER);

        assertEquals(2L, views.get(0).id());
        assertEquals(1L, views.get(1).id());
        assertEquals(3L, views.get(1).contactRevealCount());
        verify(contactRevealPort, times(1)).countByTripIds(anyCollection());
    }
}
