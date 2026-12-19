package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.emailverification.EmailVerificationTokenPersistenceAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.passwordreset.PasswordResetTokenPersistenceAdapter;
import com.autolendio.autolendio_analytics.domain.model.auth.EmailVerificationToken;
import com.autolendio.autolendio_analytics.domain.model.auth.PasswordResetToken;
import com.autolendio.autolendio_analytics.domain.model.auth.TokenHash;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.*;

/**
 * V50: the reset and verification tables keep the SHA-256 of the value in the email's link,
 * never the value, so a copy of the database can't reset a password or verify an account.
 */
@Testcontainers
@DataJpaTest
@Import({PasswordResetTokenPersistenceAdapter.class, EmailVerificationTokenPersistenceAdapter.class})
class OneTimeTokenPersistenceIT {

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

    @Autowired private PasswordResetTokenPersistenceAdapter resetTokens;
    @Autowired private EmailVerificationTokenPersistenceAdapter verificationTokens;
    @Autowired private EntityManager em;

    @Test
    void storesOnlyTheHashOfTheLinkValue() {
        PasswordResetToken reset = PasswordResetToken.create("user-1");
        EmailVerificationToken verification = EmailVerificationToken.create("user-1");
        resetTokens.save(reset);
        verificationTokens.save(verification);
        em.flush();

        assertEquals(TokenHash.of(reset.getToken()), stored("password_reset_tokens", reset.getId().value()));
        assertEquals(TokenHash.of(verification.getToken()), stored("email_verification_tokens", verification.getId().value()));
    }

    @Test
    void findsATokenByTheLinkValueAndNeverByTheStoredHash() {
        PasswordResetToken reset = PasswordResetToken.create("user-1");
        EmailVerificationToken verification = EmailVerificationToken.create("user-1");
        resetTokens.save(reset);
        verificationTokens.save(verification);
        clear();

        PasswordResetToken foundReset = resetTokens.findByToken(reset.getToken()).orElseThrow();
        assertEquals(reset.getId(), foundReset.getId());
        assertNull(foundReset.getToken(), "a token read back has no link value");
        assertEquals(verification.getId(), verificationTokens.findByToken(verification.getToken()).orElseThrow().getId());

        assertTrue(resetTokens.findByToken(TokenHash.of(reset.getToken())).isEmpty());
        assertTrue(verificationTokens.findByToken(TokenHash.of(verification.getToken())).isEmpty());
        assertTrue(resetTokens.findByToken("").isEmpty());
        assertTrue(verificationTokens.findByToken(null).isEmpty());
    }

    @Test
    void aTokenMarkedUsedKeepsItsHash() {
        PasswordResetToken reset = PasswordResetToken.create("user-1");
        EmailVerificationToken verification = EmailVerificationToken.create("user-1");
        resetTokens.save(reset);
        verificationTokens.save(verification);
        clear();

        resetTokens.save(resetTokens.findByToken(reset.getToken()).orElseThrow().markUsed());
        verificationTokens.save(verificationTokens.findByToken(verification.getToken()).orElseThrow().markUsed());
        clear();

        assertTrue(resetTokens.findByToken(reset.getToken()).orElseThrow().isUsed());
        assertTrue(verificationTokens.findByToken(verification.getToken()).orElseThrow().isUsed());
    }

    private String stored(String table, String id) {
        return (String) em.createNativeQuery("SELECT token FROM " + table + " WHERE id = :id")
                .setParameter("id", id)
                .getSingleResult();
    }

    private void clear() {
        em.flush();
        em.clear();
    }
}
