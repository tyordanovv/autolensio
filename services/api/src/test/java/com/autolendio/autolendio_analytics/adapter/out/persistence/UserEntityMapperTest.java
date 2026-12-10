package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.user.UserEntityMapper;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserEntity;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UserEntityMapperTest {

    private final UserEntityMapper mapper = new UserEntityMapper();

    /** User.PasswordHash rejects anything under 60 chars, so this is a real-length bcrypt hash. */
    private static final String BCRYPT_HASH = "$2a$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/LewdBPj4J/HS.hK9K";

    private UserEntity persistedUser() {
        UserEntity entity = new UserEntity();
        entity.setId(UUID.randomUUID().toString());
        entity.setEmail("dealer@example.com");
        entity.setFirstName("Иван");
        entity.setLastName("Петров");
        entity.setPasswordHash(BCRYPT_HASH);
        entity.setPhone("+359888123456");
        entity.setCountry("BG");
        entity.setOfficialDealer(true);
        entity.setDealershipName("Chaika Cars");
        entity.setDealershipCity("Бургас");
        entity.setAccountType("DEALER");
        entity.setCarrierVerified(false);
        entity.setStorefrontUrl("https://chaikacars.mobile.bg");
        entity.setPendingStorefrontUrl("https://othercars.mobile.bg");
        entity.setEmailVerified(true);
        entity.setActive(true);
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        entity.setLastLoginAt(Instant.now());
        entity.setLastSeenAt(Instant.now());
        entity.setEmailVerifiedAt(Instant.now());
        entity.setServiceNotifications(false);
        entity.setServiceNotificationsUpdatedAt(Instant.now());
        entity.setMarketingConsent(true);
        entity.setMarketingConsentUpdatedAt(Instant.now());
        entity.setTermsAcceptedAt(Instant.now());
        entity.setTermsVersion("2026-07-13-draft");
        entity.setUnsubscribeToken("token-123");
        return entity;
    }

    /**
     * Regression: {@code save()} maps the domain object back to a brand-new entity and merges it,
     * so any column the domain model doesn't carry is written back as NULL. Losing
     * {@code storefront_url} this way silently breaks the scraper's nightly auto-mapping, which
     * reads that column — and it happened on every login, since login saves {@code withLastLogin()}.
     */
    @Test
    void preservesStorefrontUrlAcrossAnEntityRoundTrip() {
        User domain = mapper.toDomain(persistedUser());
        assertEquals("https://chaikacars.mobile.bg", domain.getStorefrontUrl());

        UserEntity remapped = mapper.toEntity(domain.withLastLogin());

        assertEquals("https://chaikacars.mobile.bg", remapped.getStorefrontUrl());
    }

    @Test
    void keepsAnUnconnectedStorefrontNull() {
        UserEntity entity = persistedUser();
        entity.setStorefrontUrl(null);

        UserEntity remapped = mapper.toEntity(mapper.toDomain(entity));

        assertNull(remapped.getStorefrontUrl());
    }

    @Test
    void carriesEveryPersistedFieldBothWays() {
        UserEntity original = persistedUser();

        UserEntity remapped = mapper.toEntity(mapper.toDomain(original));

        assertEquals(original.getId(), remapped.getId());
        assertEquals(original.getEmail(), remapped.getEmail());
        assertEquals(original.getFirstName(), remapped.getFirstName());
        assertEquals(original.getLastName(), remapped.getLastName());
        assertEquals(original.getPasswordHash(), remapped.getPasswordHash());
        assertEquals(original.getPhone(), remapped.getPhone());
        assertEquals(original.getCountry(), remapped.getCountry());
        assertEquals(original.isOfficialDealer(), remapped.isOfficialDealer());
        assertEquals(original.getDealershipName(), remapped.getDealershipName());
        assertEquals(original.getDealershipCity(), remapped.getDealershipCity());
        assertEquals(original.getAccountType(), remapped.getAccountType());
        assertEquals(original.getCompanyName(), remapped.getCompanyName());
        assertEquals(original.getCompanyCity(), remapped.getCompanyCity());
        assertEquals(original.getCompanyEik(), remapped.getCompanyEik());
        assertEquals(original.isCarrierVerified(), remapped.isCarrierVerified());
        assertEquals(original.getStorefrontUrl(), remapped.getStorefrontUrl());
        assertEquals(original.getPendingStorefrontUrl(), remapped.getPendingStorefrontUrl());
        assertEquals(original.isEmailVerified(), remapped.isEmailVerified());
        assertEquals(original.isActive(), remapped.isActive());
        assertEquals(original.getLastLoginAt(), remapped.getLastLoginAt());
        assertEquals(original.isMarketingConsent(), remapped.isMarketingConsent());
        assertEquals(original.getTermsAcceptedAt(), remapped.getTermsAcceptedAt());
        assertEquals(original.getTermsVersion(), remapped.getTermsVersion());
        assertEquals(original.getUnsubscribeToken(), remapped.getUnsubscribeToken());
        assertEquals(original.getLastSeenAt(), remapped.getLastSeenAt());
        assertEquals(original.getEmailVerifiedAt(), remapped.getEmailVerifiedAt());
        assertEquals(original.isServiceNotifications(), remapped.isServiceNotifications());
        assertEquals(original.getServiceNotificationsUpdatedAt(), remapped.getServiceNotificationsUpdatedAt());
    }

    @Test
    void carriesCarrierCompanyFieldsAcrossAnEntityRoundTrip() {
        UserEntity entity = persistedUser();
        entity.setAccountType("CARRIER");
        entity.setCompanyName("ТрансАвто ЕООД");
        entity.setCompanyCity("Пловдив");
        entity.setCompanyEik("123456789");
        entity.setCarrierVerified(true);
        entity.setDealershipName(null);
        entity.setDealershipCity(null);
        entity.setOfficialDealer(false);

        User domain = mapper.toDomain(entity);
        assertEquals(User.AccountType.CARRIER, domain.getAccountType());
        assertTrue(domain.isCarrier());
        assertTrue(domain.isCarrierVerified());

        UserEntity remapped = mapper.toEntity(domain);
        assertEquals("CARRIER", remapped.getAccountType());
        assertEquals("ТрансАвто ЕООД", remapped.getCompanyName());
        assertEquals("Пловдив", remapped.getCompanyCity());
        assertEquals("123456789", remapped.getCompanyEik());
        assertTrue(remapped.isCarrierVerified());
    }

    @Test
    void carriesGoogleSubjectBothWays() {
        UserEntity entity = persistedUser();
        entity.setGoogleSubject("google-sub-123");

        User domain = mapper.toDomain(entity);
        assertEquals("google-sub-123", domain.getGoogleSubject());
        assertTrue(domain.isGoogleLinked());

        // A login save must never unlink Google.
        assertEquals("google-sub-123", mapper.toEntity(domain.withLastLogin()).getGoogleSubject());
    }

    @Test
    void mapsAGoogleOnlyAccountWithoutAPassword() {
        UserEntity entity = persistedUser();
        entity.setPasswordHash(null);
        entity.setGoogleSubject("google-sub-123");

        User domain = mapper.toDomain(entity);
        assertFalse(domain.hasPassword());
        assertFalse(domain.isPasswordValid("anything", (raw, hash) -> true));

        assertNull(mapper.toEntity(domain).getPasswordHash());
    }
}
