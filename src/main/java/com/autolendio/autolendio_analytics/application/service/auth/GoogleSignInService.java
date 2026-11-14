package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.GoogleRegisterCommand;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailAlreadyExistsException;
import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleAccountMismatchException;
import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;
import com.autolendio.autolendio_analytics.domain.model.auth.GoogleIdentity;
import com.autolendio.autolendio_analytics.domain.model.auth.GoogleSignInResult;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.car.StorefrontUrls;
import com.autolendio.autolendio_analytics.domain.port.in.auth.GoogleSignInUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.GoogleIdTokenVerifierPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.GoogleSignupTokenPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import com.autolendio.autolendio_analytics.infrastructure.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * "Continue with Google" for dealers and carriers.
 *
 * <p>An existing account is found by Google's stable subject id first, then by email (case
 * insensitive). Finding it by email links it, so from then on the subject is what matches. With no
 * account, the caller gets a signup token and completes registration with the same profile fields
 * as the password form; the account it creates is verified from the start, since Google has
 * already proven the address.
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class GoogleSignInService implements GoogleSignInUseCase {

    private final GoogleIdTokenVerifierPort googleIdTokenVerifier;
    private final GoogleSignupTokenPort signupTokens;
    private final UserQueryPort userQueryPort;
    private final JwtTokenProvider jwtTokenProvider;
    private final RegistrationImportStarter registrationImportStarter;
    private final RegistrationNotificationSender registrationNotificationSender;
    private final AppProperties appProperties;

    @Override
    public GoogleSignInResult signIn(String idToken) {
        GoogleIdentity identity = googleIdTokenVerifier.verify(idToken);

        Optional<User> existing = userQueryPort.findByGoogleSubject(identity.subject())
                .or(() -> userQueryPort.findByEmailIgnoreCase(identity.email()));

        if (existing.isEmpty()) {
            log.info("Google sign-in for an unknown account, registration required: subject={}", identity.subject());
            return new GoogleSignInResult.RegistrationRequired(
                    signupTokens.issue(identity),
                    identity.email(),
                    identity.givenName(),
                    identity.familyName());
        }

        User user = existing.get();
        if (user.isGoogleLinked() && !user.getGoogleSubject().equals(identity.subject())) {
            log.warn("Google sign-in refused, email linked to another Google account: userId={}", user.getId().value());
            throw new GoogleAccountMismatchException();
        }

        String nextPath = null;
        GoogleSignInResult.AccountLink link = GoogleSignInResult.AccountLink.ALREADY_LINKED;
        if (!user.isGoogleLinked()) {
            boolean wasVerified = user.isEmailVerified();
            link = wasVerified
                    ? GoogleSignInResult.AccountLink.LINKED
                    : GoogleSignInResult.AccountLink.LINKED_AND_VERIFIED;
            String pendingStorefrontUrl = user.getPendingStorefrontUrl();
            user = user.linkGoogleAccount(identity.subject());
            log.info("Linked Google account: userId={}, verifiedNow={}", user.getId().value(), !wasVerified);

            // Signing in with Google is this account's email verification: continue onboarding
            // exactly as the verification link would have.
            if (!wasVerified) {
                user = user.withPendingStorefrontUrl(null);
                if (pendingStorefrontUrl != null) {
                    registrationImportStarter.startAfterCommit(user.getId().value(), pendingStorefrontUrl);
                }
                nextPath = VerifyEmailService.nextPath(user, pendingStorefrontUrl);
            }
        }

        User saved = userQueryPort.save(user.withLastLogin());
        return new GoogleSignInResult.Authenticated(authResult(saved, nextPath), link);
    }

    @Override
    public AuthResult register(GoogleRegisterCommand command) {
        GoogleIdentity identity = signupTokens.parse(command.signupToken());

        if (!appProperties.legalTermsVersion().equals(command.acceptedTermsVersion())) {
            throw new IllegalArgumentException(
                    "Terms version mismatch — please refresh and accept the latest Terms of Service.");
        }
        // Covers a second tab, a double submit, or a password registration in the meantime.
        if (userQueryPort.findByGoogleSubject(identity.subject()).isPresent()
                || userQueryPort.findByEmailIgnoreCase(identity.email()).isPresent()) {
            throw new EmailAlreadyExistsException(identity.email());
        }

        String storefrontUrl = command.accountType() == User.AccountType.CARRIER
                ? null
                : StorefrontUrls.normalize(command.storefrontUrl());

        User user = User.createWithGoogle(
                identity.email(),
                identity.subject(),
                command.firstName(),
                command.lastName(),
                command.phone(),
                command.officialDealer(),
                command.officialDealer() ? command.dealershipName() : null,
                command.officialDealer() ? command.dealershipCity() : null,
                command.acceptedTermsVersion(),
                command.marketingConsent());
        if (command.accountType() == User.AccountType.CARRIER) {
            user = user.asCarrier(command.companyName(), command.companyCity(), command.companyEik());
        }

        User saved = userQueryPort.save(user);
        log.info("Registered through Google: userId={}", saved.getId().value());

        if (storefrontUrl != null) {
            registrationImportStarter.startAfterCommit(saved.getId().value(), storefrontUrl);
        }
        registrationNotificationSender.notifyTeam(saved);

        return authResult(saved, VerifyEmailService.nextPath(saved, storefrontUrl));
    }

    private AuthResult authResult(User user, String nextPath) {
        return new AuthResult(
                jwtTokenProvider.generateToken(user),
                jwtTokenProvider.getExpirationTime(),
                user.getId().value(),
                user.getEmail().value(),
                user.getAccountType(),
                nextPath);
    }
}
