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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Standardization runs as native bulk UPDATEs. Besides the label matching, the critical
 * invariant is that it never bumps updated_at: sold rows' updated_at was the source of the
 * delisted_at backfill and must not be moved by maintenance jobs.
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

    private CarOfferEntity saveOffer(String platformId, String make, String model) {
        CarOfferEntity entity = CarOfferEntity.builder()
                .platformId(platformId)
                .make(make)
                .model(model)
                .prices(List.of())
                .isForSale(false)
                .build();
        return repository.saveAndFlush(entity);
    }

    /**
     * A row as a scraper deployed before V49 writes it: no flags, but the equipment lists, a VIN
     * and a colour. {@code extrasJson} null leaves car_extras NULL.
     */
    private CarOfferEntity saveLegacyOffer(String platformId, String extrasJson) {
        CarOfferEntity saved = saveOffer(platformId, "BMW", "X5");
        em.createNativeQuery("UPDATE car_offers SET vin = 'WBA00000000000000', color = 'Черен' WHERE id = :id")
                .setParameter("id", saved.getId())
                .executeUpdate();
        if (extrasJson != null) {
            em.createNativeQuery("UPDATE car_offers SET car_extras = CAST(:extras AS jsonb) WHERE id = :id")
                    .setParameter("extras", extrasJson)
                    .setParameter("id", saved.getId())
                    .executeUpdate();
        }
        return saved;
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

    private boolean emptiedColumns(Long id) {
        return (Boolean) em.createNativeQuery("""
                        SELECT car_extras IS NULL AND vin IS NULL AND color IS NULL
                        FROM car_offers WHERE id = :id
                        """)
                .setParameter("id", id)
                .getSingleResult();
    }

    // ── listing flags ────────────────────────────────────────────────────────

    @Test
    void setsAllWheelDriveWhenAListHolds4x4() {
        Long id = saveLegacyOffer("P1", "{\"Други\": [\"4x4\", \"Сервизна книжка\"]}").getId();

        int updated = adapter.extractListingFlags(500);

        assertEquals(1, updated);
        CarOfferEntity offer = reload(id);
        assertTrue(offer.getAllWheelDrive());
        assertFalse(offer.getNewImport());
        assertFalse(offer.getDamaged());
    }

    @Test
    void matches4x4CaseInsensitively() {
        Long id = saveLegacyOffer("P1", "{\"Други\": [\"4X4\"]}").getId();

        adapter.extractListingFlags(500);

        assertTrue(reload(id).getAllWheelDrive());
    }

    @Test
    void setsNewImportAndDamagedFromTheirLabels() {
        Long imported = saveLegacyOffer("P1", "{\"Други\": [\"Нов внос\"]}").getId();
        Long crashed = saveLegacyOffer("P2", "{\"Други\": [\"Катастрофирал\"]}").getId();
        Long forParts = saveLegacyOffer("P3", "{\"Специализирани\": [\"TAXI\"], \"Други\": [\"На части\"]}").getId();

        adapter.extractListingFlags(500);

        assertTrue(reload(imported).getNewImport());
        assertFalse(reload(imported).getDamaged());
        assertTrue(reload(crashed).getDamaged());
        assertTrue(reload(forParts).getDamaged());
        assertFalse(reload(forParts).getNewImport());
    }

    @Test
    void setsEveryFlagFalseWhenNoListHoldsIt() {
        Long id = saveLegacyOffer("P1", "{\"Комфорт\": [\"Климатик\"]}").getId();

        adapter.extractListingFlags(500);

        CarOfferEntity offer = reload(id);
        assertFalse(offer.getAllWheelDrive());
        assertFalse(offer.getNewImport());
        assertFalse(offer.getDamaged());
    }

    @Test
    void setsFlagsFalseWhenExtrasAreEmptyOrMissing() {
        Long empty = saveLegacyOffer("P1", "{}").getId();
        Long missing = saveLegacyOffer("P2", null).getId();

        adapter.extractListingFlags(500);

        assertFalse(reload(empty).getAllWheelDrive());
        assertFalse(reload(missing).getAllWheelDrive());
        assertFalse(reload(missing).getDamaged());
    }

    @Test
    void ignoresValuesThatAreNotLists() {
        Long id = saveLegacyOffer("P1", "{\"note\": \"4x4\", \"other\": {\"nested\": [\"4x4\"]}}").getId();

        adapter.extractListingFlags(500);

        assertFalse(reload(id).getAllWheelDrive());
    }

    @Test
    void toleratesExtrasThatAreNotAnObject() {
        Long id = saveLegacyOffer("P1", "[\"4x4\"]").getId();

        adapter.extractListingFlags(500);

        assertFalse(reload(id).getAllWheelDrive());
    }

    @Test
    void emptiesTheEquipmentListsAndTheVin() {
        Long id = saveLegacyOffer("P1", "{\"Други\": [\"4x4\"]}").getId();

        adapter.extractListingFlags(500);

        assertTrue(emptiedColumns(id));
    }

    @Test
    void leavesRowsThatAlreadyHaveTheirFlagsAlone() {
        Long id = saveLegacyOffer("P1", "{\"Други\": [\"4x4\"]}").getId();
        em.createNativeQuery("UPDATE car_offers SET all_wheel_drive = false, new_import = false, damaged = false WHERE id = :id")
                .setParameter("id", id)
                .executeUpdate();

        assertEquals(0, adapter.extractListingFlags(500));
        assertFalse(reload(id).getAllWheelDrive());
    }

    @Test
    void doesNotBumpUpdatedAtOnProcessedRows() {
        CarOfferEntity saved = saveLegacyOffer("P1", "{\"Други\": [\"4x4\"]}");
        LocalDateTime updatedAtBefore = saved.getUpdatedAt();
        assertNotNull(updatedAtBefore);

        adapter.extractListingFlags(500);

        CarOfferEntity after = reload(saved.getId());
        assertTrue(after.getAllWheelDrive());
        assertEquals(updatedAtBefore, after.getUpdatedAt());
    }

    @Test
    void skipsAlreadyProcessedRowsAndReturnsZeroWhenDone() {
        saveLegacyOffer("P1", "{\"Други\": [\"4x4\"]}");

        assertEquals(1, adapter.extractListingFlags(500));
        em.clear();
        assertEquals(0, adapter.extractListingFlags(500));
    }

    @Test
    void respectsBatchSize() {
        saveLegacyOffer("P1", "{}");
        saveLegacyOffer("P2", "{}");
        saveLegacyOffer("P3", "{}");

        assertEquals(2, adapter.extractListingFlags(2));
        em.clear();
        assertEquals(1, adapter.extractListingFlags(2));
    }

    // ── make and model casing ────────────────────────────────────────────────

    @Test
    void rewritesMakeToMatchCanonicalCasing() {
        saveGeneration("Honda");
        Long id = saveOffer("P1", "honda", "X5").getId();

        int updated = adapter.standardizeMakeCasing(500);

        assertEquals(1, updated);
        assertEquals("Honda", reload(id).getMake());
    }

    @Test
    void leavesAlreadyCanonicalMakeUntouched() {
        saveGeneration("Honda");
        Long id = saveOffer("P1", "Honda", "X5").getId();

        int updated = adapter.standardizeMakeCasing(500);

        assertEquals(0, updated);
        assertEquals("Honda", reload(id).getMake());
    }

    @Test
    void leavesMakeUntouchedWhenNoCanonicalGenerationExists() {
        Long id = saveOffer("P1", "honda", "X5").getId();

        int updated = adapter.standardizeMakeCasing(500);

        assertEquals(0, updated);
        assertEquals("honda", reload(id).getMake());
    }

    @Test
    void skipsAlreadyStandardizedMakesAndReturnsZeroWhenDone() {
        saveGeneration("Honda");
        saveOffer("P1", "honda", "X5");

        assertEquals(1, adapter.standardizeMakeCasing(500));
        em.clear();
        assertEquals(0, adapter.standardizeMakeCasing(500));
    }

    @Test
    void respectsBatchSizeForMakeCasing() {
        saveGeneration("Honda");
        saveOffer("P1", "honda", "X5");
        saveOffer("P2", "honda", "X5");
        saveOffer("P3", "honda", "X5");

        assertEquals(2, adapter.standardizeMakeCasing(2));
        em.clear();
        assertEquals(1, adapter.standardizeMakeCasing(2));
    }

    @Test
    void rewritesModelToMatchCanonicalCasingForSameMake() {
        saveGeneration("Honda", "Civic");
        Long id = saveOffer("P1", "Honda", "civic").getId();

        int updated = adapter.standardizeModelCasing(500);

        assertEquals(1, updated);
        assertEquals("Civic", reload(id).getModel());
    }

    @Test
    void leavesAlreadyCanonicalModelUntouched() {
        saveGeneration("Honda", "Civic");
        Long id = saveOffer("P1", "Honda", "Civic").getId();

        int updated = adapter.standardizeModelCasing(500);

        assertEquals(0, updated);
        assertEquals("Civic", reload(id).getModel());
    }

    @Test
    void doesNotCrossMakesWhenMatchingCanonicalModel() {
        // same model text under a different make must not borrow that make's casing
        saveGeneration("Honda", "Civic");
        Long id = saveOffer("P1", "Toyota", "civic").getId();

        int updated = adapter.standardizeModelCasing(500);

        assertEquals(0, updated);
        assertEquals("civic", reload(id).getModel());
    }

    @Test
    void skipsAlreadyStandardizedModelsAndReturnsZeroWhenDone() {
        saveGeneration("Honda", "Civic");
        saveOffer("P1", "Honda", "civic");

        assertEquals(1, adapter.standardizeModelCasing(500));
        em.clear();
        assertEquals(0, adapter.standardizeModelCasing(500));
    }

    @Test
    void respectsBatchSizeForModelCasing() {
        saveGeneration("Honda", "Civic");
        saveOffer("P1", "Honda", "civic");
        saveOffer("P2", "Honda", "civic");
        saveOffer("P3", "Honda", "civic");

        assertEquals(2, adapter.standardizeModelCasing(2));
        em.clear();
        assertEquals(1, adapter.standardizeModelCasing(2));
    }
}
