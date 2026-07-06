package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer.CarOfferStandardizationAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarGenerationEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarOfferEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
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

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Standardization runs as a native bulk UPDATE. Besides the keyword matching, the
 * critical invariant is that it never bumps updated_at: sold rows' updated_at was the
 * source of the delisted_at backfill and must not be moved by maintenance jobs.
 */
@Testcontainers
@DataJpaTest
@Import(CarOfferStandardizationAdapter.class)
class CarOfferStandardizationIT {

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

    @Autowired
    private CarOfferAnalyticsRepository repository;

    @Autowired
    private CarOfferStandardizationAdapter adapter;

    @Autowired
    private EntityManager em;

    @BeforeEach
    void cleanUp() {
        repository.deleteAll();
        em.createQuery("DELETE FROM CarGenerationEntity").executeUpdate();
    }

    private CarOfferEntity saveOffer(String platformId, Map<String, Object> carExtras) {
        return saveOffer(platformId, "BMW", carExtras);
    }

    private CarOfferEntity saveOffer(String platformId, String make, Map<String, Object> carExtras) {
        return saveOffer(platformId, make, "X5", carExtras);
    }

    private CarOfferEntity saveOffer(String platformId, String make, String model, Map<String, Object> carExtras) {
        CarOfferEntity entity = CarOfferEntity.builder()
                .platformId(platformId)
                .make(make)
                .model(model)
                .carExtras(carExtras)
                .prices(List.of())
                .isForSale(false)
                .build();
        return repository.saveAndFlush(entity);
    }

    private void saveGeneration(String make) {
        saveGeneration(make, "X5");
    }

    private void saveGeneration(String make, String model) {
        CarGenerationEntity entity = CarGenerationEntity.builder()
                .make(make)
                .model(model)
                .generationName("G1")
                .build();
        em.persist(entity);
        em.flush();
    }

    private CarOfferEntity reload(Long id) {
        em.flush();
        em.clear();
        return repository.findById(id).orElseThrow();
    }

    @Test
    void setsTrueWhenExtrasContain4x4() {
        Map<String, Object> extras = new HashMap<>();
        extras.put("drivetrain", List.of("4x4", "other value"));
        Long id = saveOffer("P1", extras).getId();

        int updated = adapter.standardizeAllWheelDrive(500);

        assertEquals(1, updated);
        assertTrue(reload(id).getAllWheelDrive());
    }

    @Test
    void matches4x4CaseInsensitively() {
        Map<String, Object> extras = new HashMap<>();
        extras.put("drivetrain", List.of("4X4"));
        Long id = saveOffer("P1", extras).getId();

        adapter.standardizeAllWheelDrive(500);

        assertTrue(reload(id).getAllWheelDrive());
    }

    @Test
    void setsFalseWhenExtrasDoNotContain4x4() {
        Map<String, Object> extras = new HashMap<>();
        extras.put("drivetrain", List.of("front wheel drive"));
        Long id = saveOffer("P1", extras).getId();

        adapter.standardizeAllWheelDrive(500);

        assertFalse(reload(id).getAllWheelDrive());
    }

    @Test
    void setsFalseWhenExtrasAreEmpty() {
        Long id = saveOffer("P1", new HashMap<>()).getId();

        adapter.standardizeAllWheelDrive(500);

        assertFalse(reload(id).getAllWheelDrive());
    }

    @Test
    void setsFalseWhenExtrasAreNull() {
        Long id = saveOffer("P1", null).getId();

        adapter.standardizeAllWheelDrive(500);

        assertFalse(reload(id).getAllWheelDrive());
    }

    @Test
    void ignoresNonListExtraValues() {
        Map<String, Object> extras = new HashMap<>();
        extras.put("note", "contains 4x4 as plain text, not in a list");
        Long id = saveOffer("P1", extras).getId();

        adapter.standardizeAllWheelDrive(500);

        assertFalse(reload(id).getAllWheelDrive());
    }

    @Test
    void doesNotBumpUpdatedAtOnProcessedRows() {
        Map<String, Object> extras = new HashMap<>();
        extras.put("drivetrain", List.of("4x4"));
        CarOfferEntity saved = saveOffer("P1", extras);
        LocalDateTime updatedAtBefore = saved.getUpdatedAt();
        assertNotNull(updatedAtBefore);

        adapter.standardizeAllWheelDrive(500);

        CarOfferEntity after = reload(saved.getId());
        assertTrue(after.getAllWheelDrive());
        assertEquals(updatedAtBefore, after.getUpdatedAt());
    }

    @Test
    void skipsAlreadyProcessedRowsAndReturnsZeroWhenDone() {
        Map<String, Object> extras = new HashMap<>();
        extras.put("drivetrain", List.of("4x4"));
        saveOffer("P1", extras);

        assertEquals(1, adapter.standardizeAllWheelDrive(500));
        em.clear();
        assertEquals(0, adapter.standardizeAllWheelDrive(500));
    }

    @Test
    void respectsBatchSize() {
        saveOffer("P1", new HashMap<>());
        saveOffer("P2", new HashMap<>());
        saveOffer("P3", new HashMap<>());

        assertEquals(2, adapter.standardizeAllWheelDrive(2));
        em.clear();
        assertEquals(1, adapter.standardizeAllWheelDrive(2));
    }

    @Test
    void rewritesMakeToMatchCanonicalCasing() {
        saveGeneration("Honda");
        Long id = saveOffer("P1", "honda", new HashMap<>()).getId();

        int updated = adapter.standardizeMakeCasing(500);

        assertEquals(1, updated);
        assertEquals("Honda", reload(id).getMake());
    }

    @Test
    void leavesAlreadyCanonicalMakeUntouched() {
        saveGeneration("Honda");
        Long id = saveOffer("P1", "Honda", new HashMap<>()).getId();

        int updated = adapter.standardizeMakeCasing(500);

        assertEquals(0, updated);
        assertEquals("Honda", reload(id).getMake());
    }

    @Test
    void leavesMakeUntouchedWhenNoCanonicalGenerationExists() {
        Long id = saveOffer("P1", "honda", new HashMap<>()).getId();

        int updated = adapter.standardizeMakeCasing(500);

        assertEquals(0, updated);
        assertEquals("honda", reload(id).getMake());
    }

    @Test
    void skipsAlreadyStandardizedMakesAndReturnsZeroWhenDone() {
        saveGeneration("Honda");
        saveOffer("P1", "honda", new HashMap<>());

        assertEquals(1, adapter.standardizeMakeCasing(500));
        em.clear();
        assertEquals(0, adapter.standardizeMakeCasing(500));
    }

    @Test
    void respectsBatchSizeForMakeCasing() {
        saveGeneration("Honda");
        saveOffer("P1", "honda", new HashMap<>());
        saveOffer("P2", "honda", new HashMap<>());
        saveOffer("P3", "honda", new HashMap<>());

        assertEquals(2, adapter.standardizeMakeCasing(2));
        em.clear();
        assertEquals(1, adapter.standardizeMakeCasing(2));
    }

    @Test
    void rewritesModelToMatchCanonicalCasingForSameMake() {
        saveGeneration("Honda", "Civic");
        Long id = saveOffer("P1", "Honda", "civic", new HashMap<>()).getId();

        int updated = adapter.standardizeModelCasing(500);

        assertEquals(1, updated);
        assertEquals("Civic", reload(id).getModel());
    }

    @Test
    void leavesAlreadyCanonicalModelUntouched() {
        saveGeneration("Honda", "Civic");
        Long id = saveOffer("P1", "Honda", "Civic", new HashMap<>()).getId();

        int updated = adapter.standardizeModelCasing(500);

        assertEquals(0, updated);
        assertEquals("Civic", reload(id).getModel());
    }

    @Test
    void doesNotCrossMakesWhenMatchingCanonicalModel() {
        // same model text under a different make must not borrow that make's casing
        saveGeneration("Honda", "Civic");
        Long id = saveOffer("P1", "Toyota", "civic", new HashMap<>()).getId();

        int updated = adapter.standardizeModelCasing(500);

        assertEquals(0, updated);
        assertEquals("civic", reload(id).getModel());
    }

    @Test
    void skipsAlreadyStandardizedModelsAndReturnsZeroWhenDone() {
        saveGeneration("Honda", "Civic");
        saveOffer("P1", "Honda", "civic", new HashMap<>());

        assertEquals(1, adapter.standardizeModelCasing(500));
        em.clear();
        assertEquals(0, adapter.standardizeModelCasing(500));
    }

    @Test
    void respectsBatchSizeForModelCasing() {
        saveGeneration("Honda", "Civic");
        saveOffer("P1", "Honda", "civic", new HashMap<>());
        saveOffer("P2", "Honda", "civic", new HashMap<>());
        saveOffer("P3", "Honda", "civic", new HashMap<>());

        assertEquals(2, adapter.standardizeModelCasing(2));
        em.clear();
        assertEquals(1, adapter.standardizeModelCasing(2));
    }
}
