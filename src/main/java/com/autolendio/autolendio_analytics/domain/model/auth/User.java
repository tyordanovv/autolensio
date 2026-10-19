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
     * DEALER (the original, and still default, audience) or CARRIER — a transport company
     * that posts/searches trips instead of using the market-analytics side of the app.
     * Drives both the frontend's role routing and the backend's {@code ROLE_DEALER}/
     * {@code ROLE_CARRIER} authority (see {@code CustomUserDetailsService}).
     */
    private final AccountType accountType;
    /** Carrier company name. Null for dealers — {@link #dealershipName} is their equivalent. */
    private final String companyName;
    /** Carrier company city. Null for dealers — {@link #dealershipCity} is their equivalent. */
    private final String companyCity;
    /** Bulgarian company registration number (ЕИК). Optional even for carriers. */
    private final String companyEik;
    /**
     * Set by an admin after checking a carrier company (phone call + ЕИК). Unverified carriers
     * can still publish trips — they are just labeled accordingly wherever a dealer sees them.
     */
    private final boolean carrierVerified;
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
    /** When the email was verified; null for unverified accounts and for anything verified before V40. */
    private final Instant emailVerifiedAt;
    private final boolean isActive;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final Instant lastLoginAt;
    /**
     * Last authenticated request, throttled to one write an hour. Unlike {@link #lastLoginAt} it
     * moves while a dealer stays signed in, so it is the field "is this dealer still using the
     * app" questions (and email re-engagement) should read.
     */
    private final Instant lastSeenAt;
    private final boolean marketingConsent;
    private final Instant marketingConsentUpdatedAt;
    /**
     * Opt-out switch for product notifications about the user's own account (onboarding nudges,
     * garage updates) — separate from {@link #marketingConsent}, which covers campaigns. True
     * by default: these are part of the service a dealer signed up for.
     */
    private final boolean serviceNotifications;
    private final Instant serviceNotificationsUpdatedAt;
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
                .accountType(AccountType.DEALER)
                .emailVerified(false)
                .isActive(false)
                .createdAt(now)
                .updatedAt(now)
                .marketingConsent(marketingConsent)
                .marketingConsentUpdatedAt(now)
                .serviceNotifications(true)
                .serviceNotificationsUpdatedAt(now)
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
        Instant now = Instant.now();
        return toBuilder()
                .emailVerified(true)
                .emailVerifiedAt(now)
                .isActive(true)
                .updatedAt(now)
                .build();
    }

    public User withPendingStorefrontUrl(String normalizedUrl) {
        return toBuilder()
                .pendingStorefrontUrl(normalizedUrl)
                .build();
    }

    /**
     * Turns a freshly {@link #create}d user into a carrier. Applied after {@code create()}
     * rather than folded into its parameter list — like {@link #withPendingStorefrontUrl} —
     * because only one of the two account types ever needs these fields.
     */
    public User asCarrier(String companyName, String companyCity, String companyEik) {
        return toBuilder()
                .accountType(AccountType.CARRIER)
                .companyName(companyName)
                .companyCity(companyCity)
                .companyEik(companyEik)
                .build();
    }

    public User withCarrierVerified(boolean verified) {
        return toBuilder()
                .carrierVerified(verified)
                .updatedAt(Instant.now())
                .build();
    }

    public boolean isCarrier() {
        return accountType == AccountType.CARRIER;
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

    public User withServiceNotifications(boolean enabled) {
        Instant now = Instant.now();
        return toBuilder()
                .serviceNotifications(enabled)
                .serviceNotificationsUpdatedAt(now)
                .updatedAt(now)
                .build();
    }

    public enum AccountType {
        DEALER, CARRIER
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
