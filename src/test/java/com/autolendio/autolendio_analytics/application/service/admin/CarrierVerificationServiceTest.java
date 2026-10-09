package com.autolendio.autolendio_analytics.application.service.admin;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarrierVerificationServiceTest {

    @Mock private UserQueryPort userQueryPort;
    @InjectMocks private CarrierVerificationService service;

    private static User user(User.AccountType accountType) {
        return User.builder()
                .id(new User.UserId("user-1"))
                .email(new User.Email("x@example.com"))
                .accountType(accountType)
                .build();
    }

    @Test
    void setsCarrierVerifiedOnACarrierAccount() {
        when(userQueryPort.findById("user-1")).thenReturn(Optional.of(user(User.AccountType.CARRIER)));
        when(userQueryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.setVerified("user-1", true);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userQueryPort).save(saved.capture());
        assertEquals(true, saved.getValue().isCarrierVerified());
    }

    @Test
    void rejectsADealerAccount() {
        when(userQueryPort.findById("user-1")).thenReturn(Optional.of(user(User.AccountType.DEALER)));

        assertThrows(IllegalArgumentException.class, () -> service.setVerified("user-1", true));
        verify(userQueryPort, never()).save(any());
    }

    @Test
    void rejectsAnUnknownUser() {
        when(userQueryPort.findById("missing")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.setVerified("missing", true));
    }
}
