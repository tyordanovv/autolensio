package com.autolendio.autolendio_analytics.domain.model.auth;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;
import java.util.function.BiPredicate;

@Getter
@Builder(toBuilder = true)
public class User {

    /** The platform currently operates in Bulgaria only — every registration is stamped BG. */
    public static final String DEFAULT_COUNTRY = "BG";

    private final UserId id;
    private final Email email;
    private final String firstName;
    private final String lastName;
    private final PasswordHash passwordHash;
    private final String phone;
    private final String country;
    private final boolean officialDealer;
    private final String dealershipName;
    private final String dealershipCity;
    /**
     * Normalized mobile.bg storefront URL from the dealer's last successful import scan, read by
     * the scraper nightly to auto-map new offers. Written only by
     * {@code DealerStorefrontCommandPort}, never set here — but it must round-trip through this
     * model, because {@code UserEntityMapper.toEntity} rebuilds the whole entity and any field
     * missing here is merged back as NULL by every ordinary save (login, password change, …).
     */
    private final String storefrontUrl;
    /**
     * Storefront link entered at registration, already normalized, waiting for email
     * verification to start the import. Never a scanned URL — that is {@link #storefrontUrl}.
     */
    private final String pendingStorefrontUrl;
    private final boolean emailVerified;
    private final boolean isActive;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final Instant lastLoginAt;
    private final boolean marketingConsent;
    private final Instant marketingConsentUpdatedAt;
    private final Instant termsAcceptedAt;
    private final String termsVersion;
    private final String unsubscribeToken;

    public static User create(String email,
                              String passwordHash,
                              String firstName,
                              String lastName,
                              String phone,
                              boolean officialDealer,
                              String dealershipName,
                              String dealershipCity,
                              String termsVersion,
                              boolean marketingConsent) {
        Instant now = Instant.now();
        return User.builder()
                .id(UserId.generate())
                .email(new Email(email))
                .firstName(firstName)
                .lastName(lastName)
                .passwordHash(new PasswordHash(passwordHash))
                .phone(phone)
                .country(DEFAULT_COUNTRY)
                .officialDealer(officialDealer)
                .dealershipName(dealershipName)
                .dealershipCity(dealershipCity)
                .emailVerified(false)
                .isActive(false)
                .createdAt(now)
                .updatedAt(now)
                .marketingConsent(marketingConsent)
                .marketingConsentUpdatedAt(now)
                .termsAcceptedAt(now)
                .termsVersion(termsVersion)
                .unsubscribeToken(UUID.randomUUID().toString().replace("-", ""))
                .build();
    }

    // Business methods
    public boolean isPasswordValid(String rawPassword, BiPredicate<String, String> passwordMatcher) {
        return passwordMatcher.test(rawPassword, passwordHash.value);
    }

    public User withNewPassword(String newPasswordHash) {
        return toBuilder()
                .passwordHash(new PasswordHash(newPasswordHash))
                .updatedAt(Instant.now())
                .build();
    }

    public User withEmailVerified() {
        return toBuilder()
                .emailVerified(true)
                .isActive(true)
                .updatedAt(Instant.now())
                .build();
    }

    public User withPendingStorefrontUrl(String normalizedUrl) {
        return toBuilder()
                .pendingStorefrontUrl(normalizedUrl)
                .build();
    }

    public User withLastLogin() {
        return toBuilder()
                .lastLoginAt(Instant.now())
                .build();
    }

    public User withMarketingConsent(boolean consent) {
        Instant now = Instant.now();
        return toBuilder()
                .marketingConsent(consent)
                .marketingConsentUpdatedAt(now)
                .updatedAt(now)
                .build();
    }

    // Value objects for type safety
    public record UserId(String value) {
        public static UserId generate() {
            return new UserId(UUID.randomUUID().toString());
        }

        public static UserId fromString(String value) {
            return new UserId(value);
        }
    }

    public record Email(String value) {
        public Email {
            if (value == null || !value.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
                throw new IllegalArgumentException("Invalid email address");
            }
        }
    }

    public record PasswordHash(String value) {
        public PasswordHash {
            if (value == null || value.length() < 60) {
                throw new IllegalArgumentException("Invalid password hash");
            }
        }
    }
}
