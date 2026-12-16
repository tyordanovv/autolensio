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
    /** Null for an account created through Google sign-in that has never set a password. */
    private final PasswordHash passwordHash;
    /**
     * Google's stable account id (the ID token's {@code sub}), set once the account signs in with
     * Google. Logins match on this, not on the email, which can change hands.
     */
    private final String googleSubject;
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
        return newAccount(email, firstName, lastName, phone, officialDealer, dealershipName, dealershipCity,
                termsVersion, marketingConsent)
                .passwordHash(new PasswordHash(passwordHash))
                .build();
    }

    /**
     * A registration completed through Google. Google has already proven the address, so the
     * account starts verified and active, and there is no password until the dealer sets one.
     */
    public static User createWithGoogle(String email,
                                        String googleSubject,
                                        String firstName,
                                        String lastName,
                                        String phone,
                                        boolean officialDealer,
                                        String dealershipName,
                                        String dealershipCity,
                                        String termsVersion,
                                        boolean marketingConsent) {
        if (googleSubject == null || googleSubject.isBlank()) {
            throw new IllegalArgumentException("Google subject is required");
        }
        Instant now = Instant.now();
        return newAccount(email, firstName, lastName, phone, officialDealer, dealershipName, dealershipCity,
                termsVersion, marketingConsent)
                .googleSubject(googleSubject)
                .emailVerified(true)
                .emailVerifiedAt(now)
                .isActive(true)
                .lastLoginAt(now)
                .build();
    }

    private static UserBuilder newAccount(String email,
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
                .unsubscribeToken(UUID.randomUUID().toString().replace("-", ""));
    }

    // Business methods
    public boolean hasPassword() {
        return passwordHash != null;
    }

    public boolean isGoogleLinked() {
        return googleSubject != null;
    }

    /** False for an account without a password, whatever is typed. */
    public boolean isPasswordValid(String rawPassword, BiPredicate<String, String> passwordMatcher) {
        return hasPassword() && rawPassword != null && passwordMatcher.test(rawPassword, passwordHash.value);
    }

    /**
     * Links this account to the Google account that just signed in with the same email.
     *
     * <p>Google has proven the address, so an unverified account becomes verified. Its password is
     * dropped in that case: nobody ever proved they own the inbox it was registered with, so it may
     * have been set by someone who registered this address first and is waiting for the real owner
     * to verify it (a "pre-hijacked" account). The owner can set a new password through "forgot
     * password". A password on an already verified account was set by the owner and is kept.
     */
    public User linkGoogleAccount(String subject) {
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("Google subject is required");
        }
        if (googleSubject != null && !googleSubject.equals(subject)) {
            throw new IllegalStateException("Account is already linked to a different Google account");
        }
        if (emailVerified) {
            return toBuilder().googleSubject(subject).updatedAt(Instant.now()).build();
        }
        return withEmailVerified().toBuilder()
                .googleSubject(subject)
                .passwordHash(null)
                .build();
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

    /**
     * A carrier editing the company details dealers see on its trips. The "Проверена фирма" label
     * vouches for one specific company, so a new name or ЕИК drops it until an admin checks again;
     * a new city or phone keeps it. Spelling-only edits (case, spacing) count as the same company.
     */
    public User withCarrierCompany(String companyName, String companyCity, String companyEik, String phone) {
        if (!isCarrier()) {
            throw new IllegalStateException("Only carrier accounts have company details");
        }
        boolean sameCompany = sameText(this.companyName, companyName) && sameText(this.companyEik, companyEik);
        return toBuilder()
                .companyName(companyName)
                .companyCity(companyCity)
                .companyEik(companyEik)
                .phone(phone)
                .carrierVerified(carrierVerified && sameCompany)
                .updatedAt(Instant.now())
                .build();
    }

    private static boolean sameText(String a, String b) {
        return normalizeText(a).equals(normalizeText(b));
    }

    private static String normalizeText(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase(java.util.Locale.ROOT);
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
