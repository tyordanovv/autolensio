package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarOfferEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.json.PriceHistoryJson;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.Activity90dProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.PriceDistributionProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.SoldPerformanceProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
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
import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

    @BeforeEach
    void setup() {
        repository.deleteAll();

        repository.save(CarOfferEntity.builder()
                .platformId("BMW123")
                .make("BMW")
                .model("320d")
                .computedGeneration("G01")
                .listingCreatedAt(LocalDate.now().minusDays(10))
                .carExtras(new HashMap<>())
                .prices(List.of())
                .isForSale(false)
                .build());

        repository.save(CarOfferEntity.builder()
                .platformId("AUDI123")
                .make("Audi")
                .model("A4")
                .computedGeneration("B9")
                .listingCreatedAt(LocalDate.now().minusDays(7))
                .carExtras(new HashMap<>())
                .prices(List.of())
                .isForSale(true)
                .build());
    }

    @Test
    void testFindSoldPerformance() {
        // Sold units are under 5 so performance projection should be empty
        List<SoldPerformanceProjection> result = repository.findSoldPerformance();
        assertEquals(0, result.size());
    }

    @Test
    void testFindSoldPerformanceWithData() {
        repository.deleteAll();

        // Create 5 sold BMWs to meet the query threshold
        for (int i = 1; i <= 5; i++) {
            repository.save(CarOfferEntity.builder()
                    .platformId("BMW_SOLD_" + i)
                    .make("BMW")
                    .model("320d")
                    .computedGeneration("G01")
                    .listingCreatedAt(LocalDate.now().minusDays(30 + i))
                    .carExtras(new HashMap<>())
                    .prices(List.of(new PriceHistoryJson(new BigDecimal(20000 + i * 500), LocalDate.now().minusDays(i).toString())))
                    .isForSale(false)
                    .build());
        }

        // Create 3 sold Audis below the threshold
        for (int i = 1; i <= 3; i++) {
            repository.save(CarOfferEntity.builder()
                    .platformId("AUDI_SOLD_" + i)
                    .make("Audi")
                    .model("A4")
                    .computedGeneration("B9")
                    .listingCreatedAt(LocalDate.now().minusDays(20 + i))
                    .carExtras(new HashMap<>())
                    .prices(List.of(new PriceHistoryJson(new BigDecimal(15000 + i * 400), LocalDate.now().minusDays(i).toString())))
                    .isForSale(false)
                    .build());
        }

        List<SoldPerformanceProjection> result = repository.findSoldPerformance();

        // Only BMW should appear since sold >= 5
        assertEquals(1, result.size());
        SoldPerformanceProjection bmw = result.getFirst();
        assertEquals("BMW", bmw.getMake());
        assertEquals("320d", bmw.getModel());
        assertEquals("G01", bmw.getComputedGeneration());
        assertEquals(5L, bmw.getSoldUnits());
        assertEquals(33, bmw.getAvgDaysToSell());
    }


    @Test
    void testFindActivityLast90Days() {
        List<Activity90dProjection> result = repository.findActivityLast90Days();

        assertEquals(2, result.size()); // BMW and Audi
        Activity90dProjection audi = result.stream()
                .filter(r -> r.getMake().equals("Audi"))
                .findFirst()
                .orElseThrow();
        assertEquals(1L, audi.getActive());
        assertEquals(0L, audi.getSoldLast90d());
    }

    @Test
    void testFindPriceDistribution() {
        repository.deleteAll();

        repository.save(CarOfferEntity.builder()
                .platformId("BMW200")
                .make("BMW")
                .model("320d")
                .computedGeneration("G01")
                .isForSale(false)
                .prices(List.of(new PriceHistoryJson(new BigDecimal("20000"), LocalDate.now().toString())))
                .carExtras(new HashMap<>())
                .listingCreatedAt(LocalDate.now().minusDays(5))
                .build());

        List<PriceDistributionProjection> result = repository.findPriceDistribution();

        assertEquals(1, result.size());
        PriceDistributionProjection view = result.getFirst();
        assertEquals("BMW", view.getMake());
        assertEquals("320d", view.getModel());
        assertEquals("G01", view.getComputedGeneration());
        assertEquals(new BigDecimal("20000.0"), view.getMedian());
    }
}
