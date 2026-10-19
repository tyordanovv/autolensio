package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.profile.EmailPreferencesView;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EmailPreferencesServiceTest {

    private static final String HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";
    private static final Instant DECIDED = Instant.parse("2026-01-01T00:00:00Z");

    private final UserQueryPort userQueryPort = mock(UserQueryPort.class);
    private final EmailPreferencesService service = new EmailPreferencesService(userQueryPort);

    @BeforeEach
    void setUp() {
        User user = User.builder().id(new User.UserId("u-1")).email(new User.Email("d@example.com"))
                .passwordHash(new User.PasswordHash(HASH))
                .marketingConsent(true).marketingConsentUpdatedAt(DECIDED)
                .serviceNotifications(true).serviceNotificationsUpdatedAt(DECIDED)
                .unsubscribeToken("tok")
                .build();
        when(userQueryPort.findByUnsubscribeToken("tok")).thenReturn(Optional.of(user));
        when(userQueryPort.findById("u-1")).thenReturn(Optional.of(user));
        when(userQueryPort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void theTwoSwitchesAreIndependent() {
        EmailPreferencesView view = service.updateByToken("tok", null, false);

        assertTrue(view.marketingConsent());
        assertFalse(view.serviceNotifications());
        assertEquals(DECIDED, view.marketingConsentUpdatedAt(), "untouched switch keeps its decision time");
    }

    @Test
    void savingAnUnchangedValueDoesNotRestampIt() {
        EmailPreferencesView view = service.updateByUserId("u-1", true, true);

        assertEquals(DECIDED, view.marketingConsentUpdatedAt());
        assertEquals(DECIDED, view.serviceNotificationsUpdatedAt());
    }

    @Test
    void oneClickUnsubscribeSwitchesOffOnlyTheNamedList() {
        EmailPreferencesView marketing = service.unsubscribe("tok", "marketing");
        assertFalse(marketing.marketingConsent());
        assertTrue(marketing.serviceNotifications());
    }

    @Test
    void unknownListsAndTokensAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> service.unsubscribe("tok", "everything"));
        assertThrows(NotFoundException.class, () -> service.unsubscribe("nope", "service"));
    }
}
