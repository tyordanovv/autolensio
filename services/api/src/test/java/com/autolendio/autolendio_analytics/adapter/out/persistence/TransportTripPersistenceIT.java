package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport.TransportTripCommandAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.transport.TransportTripQueryAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;
import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip.TripStop;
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
 * Saving an existing trip rewrites its stops. Each test runs in one transaction with the trip
 * loaded first, as ManageTripService does: the old stop rows must be gone before the new ones go
 * in, or uq_transport_trip_stop_position (trip_id, position) rejects the insert. That was the 500
 * on every trip edit and every free-spots change.
 */
@Testcontainers
@DataJpaTest
@Import({TransportTripCommandAdapter.class, TransportTripQueryAdapter.class})
class TransportTripPersistenceIT {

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

    private static final LocalDate DEPARTURE = LocalDate.now().plusDays(3);
    private static final List<TripStop> ROUTE = List.of(
            new TripStop(0, "NL", "Ротердам"),
            new TripStop(1, "DE", "Мюнхен"),
            new TripStop(2, "BG", "София"));

    @Autowired private TransportTripCommandAdapter commandAdapter;
    @Autowired private TransportTripQueryAdapter queryAdapter;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private EntityManager entityManager;

    private String carrierId;
    private Long tripId;

    @BeforeEach
    void setUp() {
        carrierId = userRepository.save(UserEntity.builder()
                .email("firma@example.com")
                .firstName("Test")
                .lastName("Carrier")
                .passwordHash("x".repeat(60))
                // Hibernate writes every mapped column, so NOT NULL columns with a DEFAULT need a value.
                .country("BG")
                .accountType("CARRIER")
                .unsubscribeToken(UUID.randomUUID().toString().replace("-", ""))
                .emailVerified(true)
                .isActive(true)
                .build()).getId();
        tripId = commandAdapter.save(TransportTrip.create(carrierId, ROUTE, DEPARTURE, 3, new BigDecimal("650"))).getId();
        // What a request sees: the trip and its stops come from the database, not from this test's cache.
        entityManager.flush();
        entityManager.clear();
    }

    private TransportTrip reload() {
        entityManager.flush();
        entityManager.clear();
        return queryAdapter.findById(tripId).orElseThrow();
    }

    @Test
    void changingFreeSpotsKeepsTheStops() {
        TransportTrip existing = queryAdapter.findById(tripId).orElseThrow();

        TransportTrip saved = commandAdapter.save(existing.withFreeSpots(1));

        assertEquals(1, saved.getFreeSpots());
        assertEquals(ROUTE, saved.getStops());
        TransportTrip stored = reload();
        assertEquals(1, stored.getFreeSpots());
        assertEquals(ROUTE, stored.getStops());
    }

    @Test
    void editingReplacesTheStopsAndTheTripFields() {
        TransportTrip existing = queryAdapter.findById(tripId).orElseThrow();
        List<TripStop> shorter = List.of(new TripStop(0, "DE", "Щутгарт"), new TripStop(1, "BG", "Варна"));

        commandAdapter.save(existing.edit(shorter, DEPARTURE.plusDays(1), 5, null));

        TransportTrip stored = reload();
        assertEquals(shorter, stored.getStops());
        assertEquals(DEPARTURE.plusDays(1), stored.getDepartureDate());
        assertEquals(5, stored.getFreeSpots());
        assertNull(stored.getPricePerCar());
    }

    @Test
    void savingTwiceInOneTransactionStillWorks() {
        TransportTrip existing = queryAdapter.findById(tripId).orElseThrow();

        TransportTrip once = commandAdapter.save(existing.withFreeSpots(2));
        commandAdapter.save(once.withFreeSpots(0));

        TransportTrip stored = reload();
        assertEquals(0, stored.getFreeSpots());
        assertEquals(ROUTE, stored.getStops());
    }

    @Test
    void capacityAndPauseAreStoredAndSurviveAnEdit() {
        TransportTrip existing = queryAdapter.findById(tripId).orElseThrow();
        assertEquals(TransportTrip.DEFAULT_CAPACITY, existing.getCapacity());
        assertTrue(existing.isActive());

        commandAdapter.save(existing.edit(ROUTE, DEPARTURE, 3, 10, null).withActive(false));
        TransportTrip paused = reload();
        assertEquals(10, paused.getCapacity());
        assertFalse(paused.isActive());

        // An ordinary save (the free-spots stepper) writes every column: nothing may fall back to a default.
        commandAdapter.save(paused.withFreeSpots(9));
        TransportTrip stored = reload();
        assertEquals(10, stored.getCapacity());
        assertFalse(stored.isActive());
        assertEquals(9, stored.getFreeSpots());
    }
}
