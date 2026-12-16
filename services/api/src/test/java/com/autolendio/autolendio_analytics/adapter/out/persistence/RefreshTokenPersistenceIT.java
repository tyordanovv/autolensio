package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.session.RefreshTokenPersistenceAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.auth.RefreshToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** V44 and the revoke/purge queries of RefreshTokenJpaRepository, on a real PostgreSQL. */
@Testcontainers
@DataJpaTest
@Import(RefreshTokenPersistenceAdapter.class)
class RefreshTokenPersistenceIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("testdb")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void overrideProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    // Microseconds: what a TIMESTAMPTZ keeps, so a value read back compares equal.
    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired private RefreshTokenPersistenceAdapter adapter;
    @Autowired private UserJpaRepository userRepository;

    private String carrierId;
    private String otherUserId;

    @BeforeEach
    void setUp() {
        carrierId = userRepository.save(user("firma@example.com")).getId();
        otherUserId = userRepository.save(user("other@example.com")).getId();
    }

    private static UserEntity user(String email) {
        return UserEntity.builder()
                .email(email)
                .firstName("Test")
                .lastName("User")
                .passwordHash("x".repeat(60))
                // Hibernate writes every mapped column, so NOT NULL columns with a DEFAULT need a value.
                .country("BG")
                .accountType("CARRIER")
                .unsubscribeToken(UUID.randomUUID().toString().replace("-", ""))
                .emailVerified(true)
                .isActive(true)
                .build();
    }

    private RefreshToken save(String userId, String sessionId, String value, Instant expiresAt) {
        return adapter.save(RefreshToken.builder()
                .userId(userId)
                .tokenHash(RefreshToken.hash(value))
                .sessionId(sessionId)
                .sessionStartedAt(NOW)
                .createdAt(NOW)
                .expiresAt(expiresAt)
                .build());
    }

    @Test
    void storesATokenAndFindsItByItsHash() {
        RefreshToken saved = save(carrierId, "session-1", "value-1", NOW.plus(Duration.ofDays(60)));

        RefreshToken found = adapter.findByHash(RefreshToken.hash("value-1")).orElseThrow();
        assertNotNull(saved.getId());
        assertEquals("session-1", found.getSessionId());
        assertEquals(NOW.plus(Duration.ofDays(60)), found.getExpiresAt());
        assertNull(found.getRotatedAt());
        assertNull(found.getRevokedAt());
        assertTrue(adapter.findByHash(RefreshToken.hash("value-2")).isEmpty());
    }

    @Test
    void savesARotationOnTheSameRow() {
        RefreshToken saved = save(carrierId, "session-1", "value-1", NOW.plus(Duration.ofDays(60)));

        adapter.save(saved.markRotated(NOW));

        assertEquals(NOW, adapter.findByHash(RefreshToken.hash("value-1")).orElseThrow().getRotatedAt());
    }

    @Test
    void theSameTokenValueCannotBeStoredTwice() {
        save(carrierId, "session-1", "value-1", NOW.plus(Duration.ofDays(60)));

        assertThrows(DataIntegrityViolationException.class,
                () -> save(carrierId, "session-2", "value-1", NOW.plus(Duration.ofDays(60))));
    }

    @Test
    void revokesOneSessionOnly() {
        save(carrierId, "session-1", "a", NOW.plus(Duration.ofDays(60)));
        save(carrierId, "session-1", "b", NOW.plus(Duration.ofDays(60)));
        save(carrierId, "session-2", "c", NOW.plus(Duration.ofDays(60)));

        assertEquals(2, adapter.revokeSession("session-1", NOW));
        assertEquals(0, adapter.revokeSession("session-1", NOW.plusSeconds(5)), "already revoked rows keep their time");

        assertEquals(NOW, adapter.findByHash(RefreshToken.hash("a")).orElseThrow().getRevokedAt());
        assertNull(adapter.findByHash(RefreshToken.hash("c")).orElseThrow().getRevokedAt());
    }

    @Test
    void revokesAUsersOtherSessionsButKeepsOne() {
        save(carrierId, "phone", "a", NOW.plus(Duration.ofDays(60)));
        save(carrierId, "laptop", "b", NOW.plus(Duration.ofDays(60)));
        save(otherUserId, "elsewhere", "c", NOW.plus(Duration.ofDays(60)));

        assertEquals(1, adapter.revokeUserSessionsExcept(carrierId, "phone", NOW));

        assertNull(adapter.findByHash(RefreshToken.hash("a")).orElseThrow().getRevokedAt());
        assertNotNull(adapter.findByHash(RefreshToken.hash("b")).orElseThrow().getRevokedAt());
        assertNull(adapter.findByHash(RefreshToken.hash("c")).orElseThrow().getRevokedAt(), "other accounts untouched");
    }

    @Test
    void revokesAllOfAUsersSessions() {
        save(carrierId, "phone", "a", NOW.plus(Duration.ofDays(60)));
        save(carrierId, "laptop", "b", NOW.plus(Duration.ofDays(60)));
        save(otherUserId, "elsewhere", "c", NOW.plus(Duration.ofDays(60)));

        assertEquals(2, adapter.revokeUserSessions(carrierId, NOW));
        assertNull(adapter.findByHash(RefreshToken.hash("c")).orElseThrow().getRevokedAt());
    }

    @Test
    void deletesOnlyExpiredTokens() {
        save(carrierId, "old", "a", NOW.minus(Duration.ofDays(1)));
        save(carrierId, "current", "b", NOW.plus(Duration.ofDays(1)));

        assertEquals(1, adapter.deleteExpiredBefore(NOW));

        assertTrue(adapter.findByHash(RefreshToken.hash("a")).isEmpty());
        assertTrue(adapter.findByHash(RefreshToken.hash("b")).isPresent());
    }

    @Test
    void deletingAUserDeletesItsTokens() {
        save(carrierId, "phone", "a", NOW.plus(Duration.ofDays(60)));

        userRepository.deleteById(carrierId);
        userRepository.flush();

        assertTrue(adapter.findByHash(RefreshToken.hash("a")).isEmpty());
    }
}
