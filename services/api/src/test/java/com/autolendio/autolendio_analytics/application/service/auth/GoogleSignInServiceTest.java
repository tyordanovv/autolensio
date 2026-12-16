package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.GoogleRegisterCommand;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailAlreadyExistsException;
import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleAccountMismatchException;
import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;
import com.autolendio.autolendio_analytics.domain.model.auth.GoogleIdentity;
import com.autolendio.autolendio_analytics.domain.model.auth.GoogleSignInResult;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.car.DealerOfferImportUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.GoogleIdTokenVerifierPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.GoogleSignupTokenPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GoogleSignInServiceTest {

    private static final String HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";
    private static final String TERMS = "2026-07-13-draft";
    private static final GoogleIdentity IDENTITY =
            new GoogleIdentity("google-sub-1", "ivan@gmail.com", "Иван", "Петров");

    @Mock private GoogleIdTokenVerifierPort verifier;
    @Mock private GoogleSignupTokenPort signupTokens;
    @Mock private UserQueryPort userQueryPort;
    @Mock private AuthSessionService authSessions;
    @Mock private DealerOfferImportUseCase dealerOfferImportUseCase;
    @Mock private RegistrationNotificationSender registrationNotificationSender;

    private GoogleSignInService service;

    @BeforeEach
    void setUp() {
        lenient().when(authSessions.start(any(), any())).thenAnswer(invocation -> new AuthResult("jwt", 86400,
                "user-1", "ivan@gmail.com", User.AccountType.DEALER, invocation.getArgument(1), "refresh-token"));
        service = new GoogleSignInService(verifier, signupTokens, userQueryPort, authSessions,
                new RegistrationImportStarter(dealerOfferImportUseCase), registrationNotificationSender,
                new AppProperties("https://dashboard.example.com", "https://api.example.com", TERMS, "https://carrier.example.com"));
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    private static void commit() {
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
    }

    private static User.UserBuilder account() {
        return User.builder()
                .id(new User.UserId("user-1"))
                .email(new User.Email("Ivan@Gmail.com"))
                .firstName("Ivan")
                .lastName("Petrov")
                .passwordHash(new User.PasswordHash(HASH))
                .accountType(User.AccountType.DEALER)
                .createdAt(Instant.now())
                .updatedAt(Instant.now());
    }

    private static User verifiedAccount() {
        return account().emailVerified(true).isActive(true).build();
    }

    private void givenGoogleSaysItIs(GoogleIdentity identity) {
        when(verifier.verify("id-token")).thenReturn(identity);
    }

    private User savedUser() {
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userQueryPort).save(saved.capture());
        return saved.getValue();
    }

    private void saveReturnsItsArgument() {
        when(userQueryPort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    // --- sign in -------------------------------------------------------------------------

    @Test
    void signsInAnAccountAlreadyLinkedToThisGoogleAccount() {
        givenGoogleSaysItIs(IDENTITY);
        when(userQueryPort.findByGoogleSubject("google-sub-1"))
                .thenReturn(Optional.of(account().emailVerified(true).isActive(true).googleSubject("google-sub-1").build()));
        saveReturnsItsArgument();

        GoogleSignInResult result = service.signIn("id-token");

        var authenticated = assertInstanceOf(GoogleSignInResult.Authenticated.class, result);
        assertEquals(GoogleSignInResult.AccountLink.ALREADY_LINKED, authenticated.link());
        AuthResult auth = authenticated.auth();
        assertEquals("jwt", auth.token());
        assertNull(auth.nextPath());
        assertNotNull(savedUser().getLastLoginAt());
        verify(userQueryPort, never()).findByEmailIgnoreCase(any());
    }

    @Test
    void linksAVerifiedPasswordAccountByEmailAndKeepsItsPassword() {
        givenGoogleSaysItIs(IDENTITY);
        when(userQueryPort.findByGoogleSubject("google-sub-1")).thenReturn(Optional.empty());
        when(userQueryPort.findByEmailIgnoreCase("ivan@gmail.com")).thenReturn(Optional.of(verifiedAccount()));
        saveReturnsItsArgument();

        var authenticated = assertInstanceOf(GoogleSignInResult.Authenticated.class, service.signIn("id-token"));
        assertEquals(GoogleSignInResult.AccountLink.LINKED, authenticated.link());

        User saved = savedUser();
        assertEquals("google-sub-1", saved.getGoogleSubject());
        assertTrue(saved.hasPassword(), "the owner set this password after verifying, so it stays");
    }

    /**
     * Pre-hijack defence: an attacker registers the victim's address with a password of their own
     * and waits. When the victim signs in with Google, that password must not survive.
     */
    @Test
    void verifiesAnUnverifiedAccountAndDropsItsUnprovenPassword() {
        givenGoogleSaysItIs(IDENTITY);
        when(userQueryPort.findByGoogleSubject("google-sub-1")).thenReturn(Optional.empty());
        when(userQueryPort.findByEmailIgnoreCase("ivan@gmail.com"))
                .thenReturn(Optional.of(account().pendingStorefrontUrl("https://autotrade95.mobile.bg").build()));
        saveReturnsItsArgument();

        var authenticated = (GoogleSignInResult.Authenticated) service.signIn("id-token");
        assertEquals(GoogleSignInResult.AccountLink.LINKED_AND_VERIFIED, authenticated.link());
        AuthResult auth = authenticated.auth();

        User saved = savedUser();
        assertTrue(saved.isEmailVerified());
        assertTrue(saved.isActive());
        assertNotNull(saved.getEmailVerifiedAt());
        assertFalse(saved.hasPassword());
        assertNull(saved.getPendingStorefrontUrl());
        assertEquals("/garage", auth.nextPath(), "continues onboarding like the verification link would");

        verifyNoInteractions(dealerOfferImportUseCase);
        commit();
        verify(dealerOfferImportUseCase).startImport("user-1", "https://autotrade95.mobile.bg");
    }

    @Test
    void refusesAnEmailLinkedToADifferentGoogleAccount() {
        givenGoogleSaysItIs(IDENTITY);
        when(userQueryPort.findByGoogleSubject("google-sub-1")).thenReturn(Optional.empty());
        when(userQueryPort.findByEmailIgnoreCase("ivan@gmail.com"))
                .thenReturn(Optional.of(account().emailVerified(true).isActive(true).googleSubject("old-sub").build()));

        assertThrows(GoogleAccountMismatchException.class, () -> service.signIn("id-token"));
        verify(userQueryPort, never()).save(any());
    }

    @Test
    void asksAnUnknownGoogleAccountToCompleteRegistration() {
        givenGoogleSaysItIs(IDENTITY);
        when(userQueryPort.findByGoogleSubject("google-sub-1")).thenReturn(Optional.empty());
        when(userQueryPort.findByEmailIgnoreCase("ivan@gmail.com")).thenReturn(Optional.empty());
        when(signupTokens.issue(IDENTITY)).thenReturn("signup-token");

        GoogleSignInResult result = service.signIn("id-token");

        var required = assertInstanceOf(GoogleSignInResult.RegistrationRequired.class, result);
        assertEquals("signup-token", required.signupToken());
        assertEquals("ivan@gmail.com", required.email());
        assertEquals("Иван", required.firstName());
        assertEquals("Петров", required.lastName());
        verify(userQueryPort, never()).save(any());
    }

    // --- register ------------------------------------------------------------------------

    private static GoogleRegisterCommand dealerCommand(String storefrontUrl) {
        return new GoogleRegisterCommand("signup-token", "Иван", "Петров", "0888123456",
                User.AccountType.DEALER, true, "Autotrade95", "Пловдив", storefrontUrl,
                null, null, null, TERMS, true);
    }

    private void givenAValidSignupTokenForANewAccount() {
        when(signupTokens.parse("signup-token")).thenReturn(IDENTITY);
        when(userQueryPort.findByGoogleSubject("google-sub-1")).thenReturn(Optional.empty());
        when(userQueryPort.findByEmailIgnoreCase("ivan@gmail.com")).thenReturn(Optional.empty());
    }

    @Test
    void registersAVerifiedGoogleAccountWithoutAPassword() {
        givenAValidSignupTokenForANewAccount();
        saveReturnsItsArgument();

        AuthResult auth = service.register(dealerCommand(null));

        User saved = savedUser();
        assertEquals("ivan@gmail.com", saved.getEmail().value(), "the email comes from Google, not the client");
        assertEquals("google-sub-1", saved.getGoogleSubject());
        assertFalse(saved.hasPassword());
        assertTrue(saved.isEmailVerified());
        assertTrue(saved.isActive());
        assertNotNull(saved.getEmailVerifiedAt());
        assertEquals(TERMS, saved.getTermsVersion());
        assertNotNull(saved.getTermsAcceptedAt());
        assertNotNull(saved.getUnsubscribeToken());
        assertTrue(saved.isMarketingConsent());
        assertEquals("Autotrade95", saved.getDealershipName());

        assertEquals("jwt", auth.token());
        assertEquals("/garage?import=1", auth.nextPath());
        verify(registrationNotificationSender).notifyTeam(saved);
    }

    @Test
    void startsTheStorefrontImportAfterCommit() {
        givenAValidSignupTokenForANewAccount();
        saveReturnsItsArgument();

        AuthResult auth = service.register(dealerCommand("https://AutoTrade95.mobile.bg/"));

        assertEquals("/garage", auth.nextPath());
        String userId = savedUser().getId().value();
        verifyNoInteractions(dealerOfferImportUseCase);
        commit();
        verify(dealerOfferImportUseCase).startImport(userId, "https://autotrade95.mobile.bg");
    }

    @Test
    void registersACarrierWithoutAStorefrontOrGarage() {
        givenAValidSignupTokenForANewAccount();
        saveReturnsItsArgument();

        AuthResult auth = service.register(new GoogleRegisterCommand("signup-token", "Иван", "Петров", "0888123456",
                User.AccountType.CARRIER, false, null, null, "https://autotrade95.mobile.bg",
                "ТрансАвто", "Пловдив", "123456789", TERMS, false));

        User saved = savedUser();
        assertTrue(saved.isCarrier());
        assertEquals("ТрансАвто", saved.getCompanyName());
        assertNull(auth.nextPath());
        commit();
        verifyNoInteractions(dealerOfferImportUseCase);
    }

    @Test
    void rejectsAnOutdatedTermsVersion() {
        when(signupTokens.parse("signup-token")).thenReturn(IDENTITY);
        GoogleRegisterCommand outdated = new GoogleRegisterCommand("signup-token", "Иван", "Петров", "0888123456",
                User.AccountType.DEALER, false, null, null, null, null, null, null, "2020-01-01", true);

        assertThrows(IllegalArgumentException.class, () -> service.register(outdated));
        verify(userQueryPort, never()).save(any());
    }

    @Test
    void refusesASecondAccountForTheSameEmail() {
        when(signupTokens.parse("signup-token")).thenReturn(IDENTITY);
        when(userQueryPort.findByGoogleSubject("google-sub-1")).thenReturn(Optional.empty());
        when(userQueryPort.findByEmailIgnoreCase("ivan@gmail.com")).thenReturn(Optional.of(verifiedAccount()));

        assertThrows(EmailAlreadyExistsException.class, () -> service.register(dealerCommand(null)));
        verify(userQueryPort, never()).save(any());
    }
}
