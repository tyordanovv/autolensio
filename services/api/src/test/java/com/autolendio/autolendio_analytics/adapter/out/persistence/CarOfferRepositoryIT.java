package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarGenerationEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarOfferEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.json.PriceHistoryJson;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.DashboardOverviewProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model.ActiveCarRawProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model.SoldCarRawProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;


@Testcontainers
@DataJpaTest
class CarOfferRepositoryIT {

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
    private EntityManager em;

    private int platformSeq = 0;

    @BeforeEach
    void cleanUp() {
        repository.deleteAll();
        em.createQuery("DELETE FROM CarGenerationEntity").executeUpdate();
        // Every dashboard fixture uses BMW/320d/G01 — the dashboard query only surfaces
        // offers whose generation is active in car_generations, so seed that row.
        saveGeneration("BMW", "320d", "G01", true);
    }

    private void saveGeneration(String make, String model, String generationName, boolean active) {
        em.persist(CarGenerationEntity.builder()
                .make(make)
                .model(model)
                .generationName(generationName)
                .active(active)
                .build());
        em.flush();
    }

    private CarOfferEntity.CarOfferEntityBuilder baseOffer(String make, String model) {
        return CarOfferEntity.builder()
                .platformId(make + "_" + model + "_" + (++platformSeq))
                .make(make)
                .model(model)
                .computedGeneration("G01")
                .prices(List.of());
    }

    /** Sold offer delisted {@code daysAgo} days ago after {@code lifetimeDays} on market. */
    private CarOfferEntity soldOffer(String make, String model, int daysAgo, int lifetimeDays, String price) {
        LocalDate delisted = LocalDate.now().minusDays(daysAgo);
        return baseOffer(make, model)
                .isForSale(false)
                .delistedAt(delisted)
                .listingCreatedAt(delisted.minusDays(lifetimeDays))
                .prices(List.of(new PriceHistoryJson(new BigDecimal(price), delisted.toString())))
                .build();
    }

    private CarOfferEntity activeOffer(String make, String model, String price) {
        return baseOffer(make, model)
                .isForSale(true)
                .listingCreatedAt(LocalDate.now().minusDays(30))
                .prices(List.of(new PriceHistoryJson(new BigDecimal(price), LocalDate.now().toString())))
                .build();
    }

    private CarOfferFilterQuery filter(String make, String model) {
        return CarOfferFilterQuery.builder().make(make).model(model).build();
    }

    // ── findSoldOffers: window, guard, population ────────────────────────────

    @Test
    void findSoldOffers_returnsOnlySoldMatchingMakeModel() {
        repository.save(soldOffer("BMW", "320d", 10, 30, "18000"));
        repository.save(activeOffer("BMW", "320d", "19000"));
        repository.save(soldOffer("Audi", "A4", 10, 30, "15000"));

        List<SoldCarRawProjection> result = repository.findSoldOffers(filter("BMW", "320d"));

        assertEquals(1, result.size());
    }

    @Test
    void findSoldOffers_soldDateIsDelistedAtNotUpdatedAt() {
        LocalDate delisted = LocalDate.now().minusDays(10);
        repository.save(soldOffer("BMW", "320d", 10, 30, "18000"));

        List<SoldCarRawProjection> result = repository.findSoldOffers(filter("BMW", "320d"));

        // updated_at is "now" (just saved); soldDate must come from delisted_at instead
        assertEquals(delisted, result.getFirst().getSoldDate());
    }

    @Test
    void findSoldOffers_excludesDelistedOlderThan90Days() {
        repository.save(soldOffer("BMW", "320d", 91, 30, "18000"));
        repository.save(soldOffer("BMW", "320d", 89, 30, "18000"));

        List<SoldCarRawProjection> result = repository.findSoldOffers(filter("BMW", "320d"));

        assertEquals(1, result.size());
        assertEquals(LocalDate.now().minusDays(89), result.getFirst().getSoldDate());
    }

    @Test
    void findSoldOffers_excludesRepostJunkLifetimesUnderTwoDays() {
        repository.save(soldOffer("BMW", "320d", 10, 0, "18000")); // same-day repost churn
        repository.save(soldOffer("BMW", "320d", 10, 1, "18000")); // 1-day flip
        repository.save(soldOffer("BMW", "320d", 10, 2, "18000")); // minimum plausible sale

        List<SoldCarRawProjection> result = repository.findSoldOffers(filter("BMW", "320d"));

        assertEquals(1, result.size());
        assertEquals(LocalDate.now().minusDays(12), result.getFirst().getListingCreatedAt());
    }

    @Test
    void findSoldOffers_excludesRowsWithoutListingCreatedAtOrDelistedAt() {
        repository.save(baseOffer("BMW", "320d")
                .isForSale(false)
                .delistedAt(LocalDate.now().minusDays(10))
                .listingCreatedAt(null)
                .build());
        repository.save(baseOffer("BMW", "320d")
                .isForSale(false)
                .delistedAt(null) // pre-backfill row without delist date
                .listingCreatedAt(LocalDate.now().minusDays(40))
                .build());

        assertEquals(0, repository.findSoldOffers(filter("BMW", "320d")).size());
    }

    @Test
    void findSoldOffers_mapsColumnsCorrectly() {
        LocalDate delisted = LocalDate.now().minusDays(10);
        repository.save(baseOffer("BMW", "320d")
                .engine("diesel")
                .gearbox("manual")
                .km(85000)
                .isForSale(false)
                .delistedAt(delisted)
                .listingCreatedAt(delisted.minusDays(20))
                .prices(List.of(new PriceHistoryJson(new BigDecimal("18000"), delisted.toString())))
                .build());

        SoldCarRawProjection row = repository.findSoldOffers(filter("BMW", "320d")).getFirst();

        assertEquals("diesel", row.getEngine());
        assertEquals("manual", row.getGearbox());
        assertEquals(85000, row.getKm());
        assertEquals(new BigDecimal("18000"), row.getLastPrice());
        assertEquals(delisted.minusDays(20), row.getListingCreatedAt());
        assertEquals(delisted, row.getSoldDate());
    }

    @Test
    void findSoldOffers_emptyPricesArrayYieldsNullLastPrice() {
        LocalDate delisted = LocalDate.now().minusDays(10);
        repository.save(baseOffer("BMW", "320d")
                .isForSale(false)
                .delistedAt(delisted)
                .listingCreatedAt(delisted.minusDays(20))
                .prices(List.of())
                .build());

        List<SoldCarRawProjection> result = repository.findSoldOffers(filter("BMW", "320d"));

        assertEquals(1, result.size());
        assertNull(result.getFirst().getLastPrice());
    }

    // ── findSoldOffers: new filter params ────────────────────────────────────

    @Test
    void findSoldOffers_filterByGearbox() {
        LocalDate delisted = LocalDate.now().minusDays(10);
        repository.save(baseOffer("BMW", "320d").gearbox("manual")
                .isForSale(false).delistedAt(delisted).listingCreatedAt(delisted.minusDays(20)).build());
        repository.save(baseOffer("BMW", "320d").gearbox("automatic")
                .isForSale(false).delistedAt(delisted).listingCreatedAt(delisted.minusDays(20)).build());

        var gearboxFilter = CarOfferFilterQuery.builder()
                .make("BMW").model("320d").gearbox("automatic").build();

        List<SoldCarRawProjection> result = repository.findSoldOffers(gearboxFilter);

        assertEquals(1, result.size());
        assertEquals("automatic", result.getFirst().getGearbox());
    }

    @Test
    void findSoldOffers_filterByAllWheelDrive() {
        LocalDate delisted = LocalDate.now().minusDays(10);
        repository.save(baseOffer("BMW", "320d").allWheelDrive(true)
                .isForSale(false).delistedAt(delisted).listingCreatedAt(delisted.minusDays(20)).build());
        repository.save(baseOffer("BMW", "320d").allWheelDrive(false)
                .isForSale(false).delistedAt(delisted).listingCreatedAt(delisted.minusDays(20)).build());
        repository.save(baseOffer("BMW", "320d") // not yet standardized
                .isForSale(false).delistedAt(delisted).listingCreatedAt(delisted.minusDays(20)).build());

        var awdFilter = CarOfferFilterQuery.builder()
                .make("BMW").model("320d").allWheelDrive(true).build();

        assertEquals(1, repository.findSoldOffers(awdFilter).size());

        var noAwdPreference = filter("BMW", "320d");
        assertEquals(3, repository.findSoldOffers(noAwdPreference).size());
    }

    /** Катастрофирал / На части listings say nothing about an intact car's price or selling time. */
    @Test
    void findSoldOffers_leavesOutDamagedCars() {
        CarOfferEntity intact = soldOffer("BMW", "320d", 10, 30, "18000");
        intact.setDamaged(false);
        CarOfferEntity damaged = soldOffer("BMW", "320d", 10, 30, "4000");
        damaged.setDamaged(true);
        repository.save(intact);
        repository.save(damaged);
        repository.save(soldOffer("BMW", "320d", 10, 30, "17000")); // flag not set yet: counted

        List<BigDecimal> prices = repository.findSoldOffers(filter("BMW", "320d")).stream()
                .map(SoldCarRawProjection::getLastPrice)
                .sorted()
                .toList();

        assertEquals(List.of(new BigDecimal("17000"), new BigDecimal("18000")), prices);
    }

    // ── findActiveOffers ─────────────────────────────────────────────────────

    @Test
    void findActiveOffers_leavesOutDamagedCars() {
        CarOfferEntity damaged = activeOffer("BMW", "320d", "4000");
        damaged.setDamaged(true);
        repository.save(damaged);
        repository.save(activeOffer("BMW", "320d", "19000"));

        List<ActiveCarRawProjection> result = repository.findActiveOffers(filter("BMW", "320d"));

        assertEquals(1, result.size());
        assertEquals(new BigDecimal("19000"), result.getFirst().getLastPrice());
    }

    @Test
    void findActiveOffers_returnsOnlyActiveMatchingFilter() {
        repository.save(activeOffer("BMW", "320d", "19000"));
        repository.save(soldOffer("BMW", "320d", 10, 30, "18000"));
        repository.save(activeOffer("Audi", "A4", "15000"));

        List<ActiveCarRawProjection> result = repository.findActiveOffers(filter("BMW", "320d"));

        assertEquals(1, result.size());
        assertEquals(new BigDecimal("19000"), result.getFirst().getLastPrice());
    }

    /**
     * Listing age has to come back from SQL as whole days counted from today, since it is what
     * the long-stayer signal ranks cars by. Two offers of different ages pin the direction —
     * the older listing must report the larger number.
     */
    @Test
    void findActiveOffers_reportsDaysListedFromTheListingDate() {
        repository.save(baseOffer("BMW", "320d")
                .isForSale(true).listingCreatedAt(LocalDate.now().minusDays(120))
                .prices(List.of(new PriceHistoryJson(new BigDecimal("19000"), LocalDate.now().toString())))
                .build());
        repository.save(activeOffer("BMW", "320d", "19000"));   // listed 30 days ago

        List<Integer> daysListed = repository.findActiveOffers(filter("BMW", "320d")).stream()
                .map(ActiveCarRawProjection::getDaysListed)
                .sorted()
                .toList();

        assertEquals(List.of(30, 120), daysListed);
    }

    @Test
    void findActiveOffers_appliesSameOptionalFilters() {
        repository.save(baseOffer("BMW", "320d").engine("diesel").gearbox("manual")
                .isForSale(true).listingCreatedAt(LocalDate.now().minusDays(5)).build());
        repository.save(baseOffer("BMW", "320d").engine("petrol").gearbox("automatic")
                .isForSale(true).listingCreatedAt(LocalDate.now().minusDays(5)).build());

        var dieselFilter = CarOfferFilterQuery.builder()
                .make("BMW").model("320d").engine("diesel").build();

        List<ActiveCarRawProjection> result = repository.findActiveOffers(dieselFilter);

        assertEquals(1, result.size());
        assertEquals("diesel", result.getFirst().getEngine());
    }

    // ── findDashboardOverview ────────────────────────────────────────────────

    @Test
    void dashboardOverview_aggregatesActivesAndValidSoldsPerGeneration() {
        // 2 actives asking 20000/22000
        repository.save(activeOffer("BMW", "320d", "20000"));
        repository.save(activeOffer("BMW", "320d", "22000"));
        // 3 valid solds: 10, 20, 30 days to sell; prices 15000/16000/17000
        repository.save(soldOffer("BMW", "320d", 10, 10, "15000"));
        repository.save(soldOffer("BMW", "320d", 10, 20, "16000"));
        repository.save(soldOffer("BMW", "320d", 10, 30, "17000"));
        // excluded: outside window, repost junk, no generation
        repository.save(soldOffer("BMW", "320d", 91, 50, "9000"));
        repository.save(soldOffer("BMW", "320d", 10, 1, "9000"));
        CarOfferEntity noGeneration = soldOffer("BMW", "320d", 10, 40, "9000");
        noGeneration.setComputedGeneration(null);
        repository.save(noGeneration);

        List<DashboardOverviewProjection> result = repository.findDashboardOverview(90);

        assertEquals(1, result.size());
        DashboardOverviewProjection row = result.getFirst();
        assertEquals("BMW", row.getMake());
        assertEquals("320d", row.getModel());
        assertEquals("G01", row.getComputedGeneration());
        assertEquals(2L, row.getActiveCount());
        assertEquals(3L, row.getSoldCount());
        assertEquals(20.0, row.getDtsMedian());
        assertEquals(15.0, row.getDtsP25());
        assertEquals(25.0, row.getDtsP75());
        assertEquals(0, new BigDecimal("16000").compareTo(row.getPriceMedian()));
        assertEquals(0, new BigDecimal("21000").compareTo(row.getAskingMedian()));
    }

    @Test
    void dashboardOverview_leavesOutDamagedCars() {
        repository.save(activeOffer("BMW", "320d", "20000"));
        repository.save(soldOffer("BMW", "320d", 10, 20, "16000"));
        CarOfferEntity damagedActive = activeOffer("BMW", "320d", "3000");
        damagedActive.setDamaged(true);
        CarOfferEntity damagedSold = soldOffer("BMW", "320d", 10, 5, "2500");
        damagedSold.setDamaged(true);
        repository.save(damagedActive);
        repository.save(damagedSold);

        DashboardOverviewProjection row = repository.findDashboardOverview(90).getFirst();

        assertEquals(1L, row.getActiveCount());
        assertEquals(1L, row.getSoldCount());
        assertEquals(0, new BigDecimal("16000").compareTo(row.getPriceMedian()));
    }

    /**
     * The stale share counts ACTIVE rows only. The sold rows here have short lifetimes on
     * purpose: if they were counted the share would fall well below the one-in-four the two
     * fresh actives and one old one produce.
     */
    @Test
    void dashboardOverview_reportsStaleShareFromActivesOnly() {
        repository.save(activeOffer("BMW", "320d", "20000"));   // listed 30 days ago
        repository.save(activeOffer("BMW", "320d", "21000"));   // listed 30 days ago
        repository.save(activeOffer("BMW", "320d", "20500"));   // listed 30 days ago
        repository.save(baseOffer("BMW", "320d")
                .isForSale(true).listingCreatedAt(LocalDate.now().minusDays(120))
                .prices(List.of(new PriceHistoryJson(new BigDecimal("22000"), LocalDate.now().toString())))
                .build());
        repository.save(soldOffer("BMW", "320d", 10, 5, "15000"));
        repository.save(soldOffer("BMW", "320d", 10, 6, "16000"));

        DashboardOverviewProjection row = repository.findDashboardOverview(90).getFirst();

        assertEquals(25, row.getStaleSharePct());   // 1 of 4 actives is past 90 days
    }

    /** The window is a parameter, so the same inventory reads differently against a tighter one. */
    @Test
    void dashboardOverview_staleShareFollowsTheConfiguredWindow() {
        repository.save(activeOffer("BMW", "320d", "20000"));   // listed 30 days ago
        repository.save(baseOffer("BMW", "320d")
                .isForSale(true).listingCreatedAt(LocalDate.now().minusDays(120))
                .prices(List.of(new PriceHistoryJson(new BigDecimal("22000"), LocalDate.now().toString())))
                .build());

        assertEquals(50, repository.findDashboardOverview(90).getFirst().getStaleSharePct());
        assertEquals(100, repository.findDashboardOverview(20).getFirst().getStaleSharePct());
    }

    /** A generation with sold rows but nothing on the market must report null, never 0%. */
    @Test
    void dashboardOverview_staleShareIsNullWithNoActiveListings() {
        repository.save(soldOffer("BMW", "320d", 10, 30, "15000"));

        assertNull(repository.findDashboardOverview(90).getFirst().getStaleSharePct());
    }

    @Test
    void dashboardOverview_windowedSoldPricesExcludeJunkAndOldSales() {
        // only this row may contribute to price stats
        repository.save(soldOffer("BMW", "320d", 10, 10, "15000"));
        // junk lifetime and out-of-window rows must not pollute price percentiles
        repository.save(soldOffer("BMW", "320d", 10, 0, "99000"));
        repository.save(soldOffer("BMW", "320d", 120, 50, "99000"));

        DashboardOverviewProjection row = repository.findDashboardOverview(90).getFirst();

        assertEquals(1L, row.getSoldCount());
        assertEquals(0, new BigDecimal("15000").compareTo(row.getPriceMedian()));
    }

    @Test
    void dashboardOverview_rowWithOnlyActivesHasNullSoldStats() {
        repository.save(activeOffer("BMW", "320d", "20000"));

        DashboardOverviewProjection row = repository.findDashboardOverview(90).getFirst();

        assertEquals(1L, row.getActiveCount());
        assertEquals(0L, row.getSoldCount());
        assertNull(row.getDtsMedian());
        assertNull(row.getPriceMedian());
        assertEquals(0, new BigDecimal("20000").compareTo(row.getAskingMedian()));
    }

    @Test
    void dashboardOverview_dropsConfigsWithNeitherActivesNorRecentValidSolds() {
        repository.save(soldOffer("BMW", "320d", 120, 50, "18000")); // only an old sale

        assertEquals(0, repository.findDashboardOverview(90).size());
    }

    @Test
    void dashboardOverview_rowWithOnlySoldsHasNullAskingMedian() {
        repository.save(soldOffer("BMW", "320d", 10, 10, "15000"));

        DashboardOverviewProjection row = repository.findDashboardOverview(90).getFirst();

        assertEquals(0L, row.getActiveCount());
        assertNull(row.getAskingMedian());
    }

    @Test
    void dashboardOverview_excludesGenerationsNotFlaggedActive() {
        // BMW/320d/G01 is active (seeded in setup); Audi/A4/B9 is deactivated
        saveGeneration("Audi", "A4", "B9", false);
        repository.save(activeOffer("BMW", "320d", "20000"));
        CarOfferEntity audiActive = activeOffer("Audi", "A4", "25000");
        audiActive.setComputedGeneration("B9");
        repository.save(audiActive);
        CarOfferEntity audiSold = soldOffer("Audi", "A4", 10, 10, "24000");
        audiSold.setComputedGeneration("B9");
        repository.save(audiSold);

        List<DashboardOverviewProjection> result = repository.findDashboardOverview(90);

        assertEquals(1, result.size());
        assertEquals("BMW", result.getFirst().getMake());
    }

    @Test
    void dashboardOverview_excludesGenerationsWithNoCarGenerationsRow() {
        // A computed_generation the catalog has never heard of must not surface either
        CarOfferEntity orphan = activeOffer("BMW", "320d", "20000");
        orphan.setComputedGeneration("G99");
        repository.save(orphan);

        assertEquals(0, repository.findDashboardOverview(90).size());
    }
}
