package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.adminemail.AdminEmailPersistenceAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.AdminEmailJpaRepository;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.AdminEmailRecipientJpaRepository;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmail;
import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmailRecipient;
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

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@DataJpaTest
@Import(AdminEmailPersistenceAdapter.class)
class AdminEmailRepositoryIT {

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

    @Autowired private AdminEmailPersistenceAdapter adapter;
    @Autowired private AdminEmailJpaRepository emailRepository;
    @Autowired private AdminEmailRecipientJpaRepository recipientRepository;
    @Autowired private UserJpaRepository userRepository;

    private String adminId;
    private String userId;

    @BeforeEach
    void setUp() {
        recipientRepository.deleteAll();
        emailRepository.deleteAll();
        userRepository.deleteAll();

        adminId = userRepository.save(user("admin@example.com")).getId();
        userId = userRepository.save(user("user@example.com")).getId();
    }

    private UserEntity user(String email) {
        return UserEntity.builder()
                .email(email)
                .firstName("Test")
                .lastName("User")
                .passwordHash("x".repeat(60))
                // V23 made users.country NOT NULL and V33 did the same for unsubscribe_token.
                // Their column DEFAULTs never apply here: Hibernate lists every mapped column in
                // the INSERT, so a null field is written as an explicit NULL rather than omitted.
                // unsubscribe_token is also UNIQUE, hence a fresh value per user.
                .country("BG")
                .unsubscribeToken(UUID.randomUUID().toString().replace("-", ""))
                .emailVerified(true)
                .isActive(true)
                .build();
    }

    private AdminEmail saveEmailWithOneRecipient() {
        AdminEmail email = AdminEmail.create("Subject", "<p>Body</p>", adminId);
        adapter.saveEmailWithRecipients(email,
                List.of(AdminEmailRecipient.create(email.getId(), userId, "user@example.com")));
        return email;
    }

    @Test
    void shouldSaveEmailWithRecipientsAtomically() {
        AdminEmail email = saveEmailWithOneRecipient();

        List<AdminEmail> emails = adapter.findAllOrderByCreatedAtDesc();
        assertEquals(1, emails.size());
        assertEquals("Subject", emails.get(0).getSubject());

        List<AdminEmailRecipient> recipients = adapter.findRecipientsByEmailIds(List.of(email.getId()));
        assertEquals(1, recipients.size());
        assertEquals(AdminEmailRecipient.DeliveryStatus.PENDING, recipients.get(0).getStatus());
        assertNotNull(recipients.get(0).getTrackingToken());
    }

    @Test
    void shouldRejectDuplicateTrackingToken() {
        AdminEmail email = AdminEmail.create("Subject", "<p>Body</p>", adminId);
        AdminEmailRecipient first = AdminEmailRecipient.create(email.getId(), userId, "user@example.com");
        AdminEmailRecipient duplicate = AdminEmailRecipient.builder()
                .id("other-id")
                .adminEmailId(email.getId())
                .userId(userId)
                .recipientEmail("user@example.com")
                .status(AdminEmailRecipient.DeliveryStatus.PENDING)
                .trackingToken(first.getTrackingToken())
                .build();

        // The test transaction defers inserts, so flush explicitly to fire the constraint.
        assertThrows(DataIntegrityViolationException.class, () -> {
            adapter.saveEmailWithRecipients(email, List.of(first, duplicate));
            recipientRepository.flush();
        });
    }

    @Test
    void shouldMarkSentAndFilterPending() {
        AdminEmail email = saveEmailWithOneRecipient();
        AdminEmailRecipient recipient = adapter.findPendingRecipients(email.getId()).get(0);

        Instant sentAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        adapter.markRecipientSent(recipient.getId(), sentAt);

        assertTrue(adapter.findPendingRecipients(email.getId()).isEmpty());
        AdminEmailRecipient updated = adapter.findRecipientsByEmailIds(List.of(email.getId())).get(0);
        assertEquals(AdminEmailRecipient.DeliveryStatus.SENT, updated.getStatus());
        assertEquals(sentAt, updated.getSentAt());
    }

    @Test
    void shouldMarkFailedWithErrorMessage() {
        AdminEmail email = saveEmailWithOneRecipient();
        AdminEmailRecipient recipient = adapter.findPendingRecipients(email.getId()).get(0);

        adapter.markRecipientFailed(recipient.getId(), Instant.now(), "SMTP down");

        AdminEmailRecipient updated = adapter.findRecipientsByEmailIds(List.of(email.getId())).get(0);
        assertEquals(AdminEmailRecipient.DeliveryStatus.FAILED, updated.getStatus());
        assertEquals("SMTP down", updated.getErrorMessage());
    }

    @Test
    void shouldMarkOpenedOnlyOnce() {
        AdminEmail email = saveEmailWithOneRecipient();
        AdminEmailRecipient recipient = adapter.findRecipientsByEmailIds(List.of(email.getId())).get(0);

        Instant firstOpen = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        adapter.markOpenedIfFirst(recipient.getTrackingToken(), firstOpen);
        adapter.markOpenedIfFirst(recipient.getTrackingToken(), firstOpen.plusSeconds(60));

        AdminEmailRecipient updated = adapter.findRecipientsByEmailIds(List.of(email.getId())).get(0);
        assertEquals(firstOpen, updated.getOpenedAt());
    }

    @Test
    void shouldIgnoreUnknownTrackingToken() {
        assertDoesNotThrow(() -> adapter.markOpenedIfFirst("no-such-token", Instant.now()));
    }

    @Test
    void shouldCascadeDeleteRecipientsWithEmail() {
        AdminEmail email = saveEmailWithOneRecipient();

        emailRepository.deleteById(email.getId());

        assertTrue(adapter.findRecipientsByEmailIds(List.of(email.getId())).isEmpty());
    }
}
