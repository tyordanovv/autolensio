package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.VerifyEmailCommand;
import com.autolendio.autolendio_analytics.domain.exception.car.ImportAlreadyRunningException;
import com.autolendio.autolendio_analytics.domain.model.auth.EmailVerificationToken;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.car.DealerOfferImportUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.EmailVerificationTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.EmailVerificationTokenQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailAlreadyVerifiedException;
import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidOrExpiredTokenException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VerifyEmailServiceTest {

    private static final String VALID_HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    @Mock private EmailVerificationTokenQueryPort tokenQueryPort;
    @Mock private EmailVerificationTokenCommandPort tokenCommandPort;
    @Mock private UserQueryPort userQueryPort;
    @Mock private AuthSessionService authSessions;
    @Mock private DealerOfferImportUseCase dealerOfferImportUseCase;

    private VerifyEmailService service;

    // verifyEmail runs inside @Transactional in production; this stands in for that so the
    // after-commit hook can be registered and then fired by hand.
    @BeforeEach
    void startSynchronization() {
        service = new VerifyEmailService(tokenQueryPort, tokenCommandPort, userQueryPort, authSessions,
                new RegistrationImportStarter(dealerOfferImportUseCase));
        lenient().when(authSessions.start(any(), any())).thenAnswer(invocation -> new AuthResult("jwt", 86400,
                "user-1", "ivan@gmail.com", User.AccountType.DEALER, invocation.getArgument(1), "refresh-token"));
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void clearSynchronization() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    private static void commit() {
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
    }

    private User unverifiedUser(String pendingStorefrontUrl) {
        return User.builder()
                .id(new User.UserId("user-1"))
                .email(new User.Email("dealer@example.com"))
                .firstName("Ivan")
                .lastName("Petrov")
                .passwordHash(new User.PasswordHash(VALID_HASH))
                .pendingStorefrontUrl(pendingStorefrontUrl)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    private void givenVerificationOf(User user) {
        EmailVerificationToken token = EmailVerificationToken.create("user-1");
        when(tokenQueryPort.findByToken("tok")).thenReturn(Optional.of(token));
        when(userQueryPort.findById("user-1")).thenReturn(Optional.of(user));
        when(userQueryPort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void landsADealerWithAStorefrontOnTheGarageThatIsLoading() {
        givenVerificationOf(unverifiedUser("https://superauto.mobile.bg"));

        assertEquals("/garage", service.verifyEmail(new VerifyEmailCommand("tok")).nextPath());
    }

    @Test
    void landsADealerWithoutAStorefrontOnTheImportDialog() {
        givenVerificationOf(unverifiedUser(null));

        assertEquals("/garage?import=1", service.verifyEmail(new VerifyEmailCommand("tok")).nextPath());
    }

    @Test
    void stampsTheVerificationTime() {
        givenVerificationOf(unverifiedUser(null));

        service.verifyEmail(new VerifyEmailCommand("tok"));

        verify(userQueryPort).save(argThat(saved -> saved.isEmailVerified() && saved.getEmailVerifiedAt() != null));
    }

    @Test
    void aReusedLinkForAVerifiedAccountSaysSoInsteadOfFailing() {
        EmailVerificationToken used = EmailVerificationToken.create("user-1").markUsed();
        when(tokenQueryPort.findByToken("tok")).thenReturn(Optional.of(used));
        when(userQueryPort.findById("user-1")).thenReturn(Optional.of(unverifiedUser(null).withEmailVerified()));

        assertThrows(EmailAlreadyVerifiedException.class, () -> service.verifyEmail(new VerifyEmailCommand("tok")));
        verify(authSessions, never()).start(any(), any());
    }

    @Test
    void aReusedLinkForAnUnverifiedAccountIsStillInvalid() {
        EmailVerificationToken used = EmailVerificationToken.create("user-1").markUsed();
        when(tokenQueryPort.findByToken("tok")).thenReturn(Optional.of(used));
        when(userQueryPort.findById("user-1")).thenReturn(Optional.of(unverifiedUser(null)));

        assertThrows(InvalidOrExpiredTokenException.class, () -> service.verifyEmail(new VerifyEmailCommand("tok")));
    }

    @Test
    void startsThePendingStorefrontImportOnlyAfterCommit() {
        givenVerificationOf(unverifiedUser("https://autotrade95.mobile.bg"));

        service.verifyEmail(new VerifyEmailCommand("tok"));

        verifyNoInteractions(dealerOfferImportUseCase);
        commit();
        verify(dealerOfferImportUseCase).startImport("user-1", "https://autotrade95.mobile.bg");
    }

    @Test
    void clearsThePendingStorefrontUrlOnVerification() {
        givenVerificationOf(unverifiedUser("https://autotrade95.mobile.bg"));

        service.verifyEmail(new VerifyEmailCommand("tok"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userQueryPort).save(saved.capture());
        assertNull(saved.getValue().getPendingStorefrontUrl());
        assertTrue(saved.getValue().isEmailVerified());
    }

    @Test
    void startsNoImportWithoutAPendingStorefront() {
        givenVerificationOf(unverifiedUser(null));

        service.verifyEmail(new VerifyEmailCommand("tok"));
        commit();

        verifyNoInteractions(dealerOfferImportUseCase);
    }

    @Test
    void anImportThatCannotStartNeverFailsVerification() {
        givenVerificationOf(unverifiedUser("https://autotrade95.mobile.bg"));
        when(dealerOfferImportUseCase.startImport(anyString(), anyString()))
                .thenThrow(new ImportAlreadyRunningException());

        service.verifyEmail(new VerifyEmailCommand("tok"));

        assertDoesNotThrow(VerifyEmailServiceTest::commit);
    }
}
