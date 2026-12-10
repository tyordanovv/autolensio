package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.RegisterUserCommand;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailAlreadyExistsException;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailRegisteredWithGoogleException;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.car.StorefrontUrls;
import com.autolendio.autolendio_analytics.domain.port.in.auth.RegisterUserUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class RegisterUserService implements RegisterUserUseCase {

    private final UserQueryPort userQueryPort;
    private final PasswordEncoder passwordEncoder;
    private final VerificationEmailSender verificationEmailSender;
    private final RegistrationNotificationSender registrationNotificationSender;
    private final AppProperties appProperties;

    @Override
    public void register(RegisterUserCommand command) {
        // Case-insensitive: "Ivan@Gmail.com" and "ivan@gmail.com" are one inbox, and a second account
        // for it would also leave Google sign-in unable to tell which one to link.
        userQueryPort.findByEmailIgnoreCase(command.email()).ifPresent(existing -> {
            // Tell a Google-created account to use Google, rather than a bare "already registered".
            throw existing.isGoogleLinked()
                    ? new EmailRegisteredWithGoogleException(command.email())
                    : new EmailAlreadyExistsException(command.email());
        });
        if (!appProperties.legalTermsVersion().equals(command.acceptedTermsVersion())) {
            throw new IllegalArgumentException(
                    "Terms version mismatch — please refresh and accept the latest Terms of Service.");
        }

        User user = User.create(
                command.email(),
                passwordEncoder.encode(command.password()),
                command.firstName(),
                command.lastName(),
                command.phone(),
                command.officialDealer(),
                command.officialDealer() ? command.dealershipName() : null,
                command.officialDealer() ? command.dealershipCity() : null,
                command.acceptedTermsVersion(),
                command.marketingConsent()
        ).withPendingStorefrontUrl(StorefrontUrls.normalize(command.storefrontUrl()));

        if (command.accountType() == User.AccountType.CARRIER) {
            user = user.asCarrier(command.companyName(), command.companyCity(), command.companyEik());
        }

        User savedUser = userQueryPort.save(user);

        verificationEmailSender.issueAndSend(savedUser);
        registrationNotificationSender.notifyTeam(savedUser);
    }
}
