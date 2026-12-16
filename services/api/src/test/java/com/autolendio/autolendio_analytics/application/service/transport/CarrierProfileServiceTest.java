package com.autolendio.autolendio_analytics.application.service.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.CarrierProfileView;
import com.autolendio.autolendio_analytics.application.dto.transport.UpdateCarrierProfileCommand;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarrierProfileServiceTest {

    private static final String CARRIER = "carrier-1";

    @Mock private UserQueryPort userQueryPort;

    @InjectMocks private CarrierProfileService service;

    private static User verifiedCarrier() {
        return User.builder()
                .id(new User.UserId(CARRIER))
                .email(new User.Email("carrier@example.com"))
                .phone("0888000000")
                .accountType(User.AccountType.CARRIER)
                .companyName("ТрансАвто ЕООД")
                .companyCity("Пловдив")
                .companyEik("204123456")
                .carrierVerified(true)
                .build();
    }

    private CarrierProfileView update(User current, String name, String city, String eik, String phone) {
        when(userQueryPort.findById(CARRIER)).thenReturn(Optional.of(current));
        when(userQueryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        return service.updateProfile(new UpdateCarrierProfileCommand(CARRIER, name, city, eik, phone));
    }

    @Test
    void newCityAndPhoneKeepTheVerifiedLabel() {
        CarrierProfileView view = update(verifiedCarrier(), "ТрансАвто ЕООД", "София", "204123456", "0899111222");

        assertTrue(view.carrierVerified());
        assertFalse(view.verificationReset());
        assertEquals("София", view.companyCity());
        assertEquals("0899111222", view.phone());
    }

    @Test
    void newCompanyNameRemovesTheVerifiedLabel() {
        CarrierProfileView view = update(verifiedCarrier(), "Друга Фирма ООД", "Пловдив", "204123456", "0888000000");

        assertFalse(view.carrierVerified());
        assertTrue(view.verificationReset());
    }

    @Test
    void newEikRemovesTheVerifiedLabel() {
        CarrierProfileView view = update(verifiedCarrier(), "ТрансАвто ЕООД", "Пловдив", "999999999", "0888000000");

        assertFalse(view.carrierVerified());
        assertTrue(view.verificationReset());
    }

    @Test
    void spellingOnlyChangesCountAsTheSameCompany() {
        CarrierProfileView view = update(verifiedCarrier(), "  трансавто   еоод ", "Пловдив", " 204123456 ", "0888000000");

        assertTrue(view.carrierVerified());
        assertFalse(view.verificationReset());
    }

    @Test
    void valuesAreTrimmedAndABlankEikIsCleared() {
        update(verifiedCarrier(), "  ТрансАвто ЕООД ", " Пловдив ", "   ", " 0888000000 ");

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userQueryPort).save(saved.capture());
        assertEquals("ТрансАвто ЕООД", saved.getValue().getCompanyName());
        assertEquals("Пловдив", saved.getValue().getCompanyCity());
        assertNull(saved.getValue().getCompanyEik());
        assertEquals("0888000000", saved.getValue().getPhone());
        // Dropping the ЕИК is a change of the vouched-for identity too.
        assertFalse(saved.getValue().isCarrierVerified());
    }

    @Test
    void anUnverifiedCarrierIsNeverReportedAsReset() {
        User unverified = verifiedCarrier().toBuilder().carrierVerified(false).build();

        CarrierProfileView view = update(unverified, "Друга Фирма ООД", "Пловдив", null, "0888000000");

        assertFalse(view.carrierVerified());
        assertFalse(view.verificationReset());
    }

    @Test
    void dealerAccountsHaveNoCompanyDetailsToEdit() {
        User dealer = verifiedCarrier().toBuilder().accountType(User.AccountType.DEALER).build();
        when(userQueryPort.findById(CARRIER)).thenReturn(Optional.of(dealer));

        assertThrows(IllegalStateException.class, () -> service.updateProfile(
                new UpdateCarrierProfileCommand(CARRIER, "X", "Y", null, "0888000000")));
        verify(userQueryPort, never()).save(any());
    }

    @Test
    void unknownUserIsNotFound() {
        when(userQueryPort.findById(CARRIER)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.updateProfile(
                new UpdateCarrierProfileCommand(CARRIER, "X", "Y", null, "0888000000")));
    }
}
