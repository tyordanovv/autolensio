package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport.TransportLoadCommandAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport.TransportLoadQueryAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad.LoadCar;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A load's cars are rows of transport_load_cars (V47), rewritten on every save like a trip's
 * stops. Each test runs in one transaction with the load read first, as ManageLoadService does:
 * the old lines must be gone before the new ones go in, or uq_transport_load_car_position
 * (load_id, position) rejects the insert.
 */
@Testcontainers
@DataJpaTest
@Import({TransportLoadCommandAdapter.class, TransportLoadQueryAdapter.class})
class TransportLoadPersistenceIT {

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

    private static final LocalDate PICKUP = LocalDate.now().plusDays(5);
    private static final List<LoadCar> FROM_AN_AUCTION = List.of(
            new LoadCar("Audi A4 Avant", 2020, 1, true),
            new LoadCar("VW Golf 8", null, 3, false));

    @Autowired private TransportLoadCommandAdapter commandAdapter;
    @Autowired private TransportLoadQueryAdapter queryAdapter;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private EntityManager entityManager;

    private String dealerId;
    private Long loadId;

    private static TransportLoad.Details details(List<LoadCar> cars) {
        return new TransportLoad.Details("DE", "Мюнхен", "BG", "София", PICKUP, PICKUP.plusDays(2),
                cars, new BigDecimal("450"));
    }

    @BeforeEach
    void setUp() {
        dealerId = userRepository.save(UserEntity.builder()
                .email("dealer@example.com")
                .firstName("Test")
                .lastName("Dealer")
                .passwordHash("x".repeat(60))
                // Hibernate writes every mapped column, so NOT NULL columns with a DEFAULT need a value.
                .country("BG")
                .accountType("DEALER")
                .unsubscribeToken(UUID.randomUUID().toString().replace("-", ""))
                .emailVerified(true)
                .isActive(true)
                .build()).getId();
        loadId = commandAdapter.save(TransportLoad.create(dealerId, details(FROM_AN_AUCTION))).getId();
        // What a request sees: the load and its cars come from the database, not from this test's cache.
        entityManager.flush();
        entityManager.clear();
    }

    private TransportLoad reload() {
        entityManager.flush();
        entityManager.clear();
        return queryAdapter.findById(loadId).orElseThrow();
    }

    @Test
    void theCarsComeBackInTheDealersOrder() {
        TransportLoad stored = reload();

        assertEquals(FROM_AN_AUCTION, stored.getCars());
        assertEquals(4, stored.getCarCount());
    }

    @Test
    void editingReplacesTheCars() {
        TransportLoad existing = queryAdapter.findById(loadId).orElseThrow();
        List<LoadCar> fewer = List.of(new LoadCar("BMW X5", 2019, 2, true));

        TransportLoad saved = commandAdapter.save(existing.edit(details(fewer)));

        assertEquals(fewer, saved.getCars());
        assertEquals(fewer, reload().getCars());
    }

    @Test
    void aLineSavedBeforeDealersWereAskedReadsBackAsNotSaid() {
        entityManager.createNativeQuery("UPDATE transport_load_cars SET drivable = NULL WHERE load_id = :id")
                .setParameter("id", loadId)
                .executeUpdate();

        assertEquals(List.of(new LoadCar("Audi A4 Avant", 2020, 1, null), new LoadCar("VW Golf 8", null, 3, null)),
                reload().getCars());
    }

    @Test
    void closingKeepsTheCars() {
        TransportLoad existing = queryAdapter.findById(loadId).orElseThrow();

        commandAdapter.save(existing.close());

        TransportLoad stored = reload();
        assertFalse(stored.isOpen());
        assertEquals(FROM_AN_AUCTION, stored.getCars());
    }

    @Test
    void listsCarryEachLoadsOwnCars() {
        List<LoadCar> mini = List.of(new LoadCar("Mini Cooper", 2021, 1, true));
        Long secondId = commandAdapter.save(TransportLoad.create(dealerId, details(mini))).getId();
        entityManager.flush();
        entityManager.clear();

        List<TransportLoad> mine = queryAdapter.findByDealerId(dealerId);
        List<TransportLoad> open = queryAdapter.findOpenWithPickupOnOrAfter(LocalDate.now());

        for (List<TransportLoad> list : List.of(mine, open)) {
            assertEquals(2, list.size());
            assertEquals(FROM_AN_AUCTION, list.stream().filter(l -> l.getId().equals(loadId)).findFirst().orElseThrow().getCars());
            assertEquals(mini, list.stream().filter(l -> l.getId().equals(secondId)).findFirst().orElseThrow().getCars());
        }
    }

    @Test
    void deletingTheLoadDeletesItsCars() {
        commandAdapter.deleteById(loadId);
        entityManager.flush();
        entityManager.clear();

        assertTrue(queryAdapter.findById(loadId).isEmpty());
        Number left = (Number) entityManager
                .createNativeQuery("SELECT COUNT(*) FROM transport_load_cars WHERE load_id = :id")
                .setParameter("id", loadId)
                .getSingleResult();
        assertEquals(0, left.intValue());
    }
}
