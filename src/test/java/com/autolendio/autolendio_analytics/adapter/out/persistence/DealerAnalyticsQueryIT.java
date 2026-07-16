package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.analytics_config.AnalyticsConfigurationQueryAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.user.UserAnalyticsUsageQueryAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.AnalyticsConfigurationEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserAnalyticsUsageEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.AnalyticsConfigurationRepository;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserAnalyticsUsageRepository;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerSearchSummary;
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

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@DataJpaTest
@Import({UserAnalyticsUsageQueryAdapter.class, AnalyticsConfigurationQueryAdapter.class})
class DealerAnalyticsQueryIT {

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

    @Autowired private UserAnalyticsUsageQueryAdapter usageAdapter;
    @Autowired private AnalyticsConfigurationQueryAdapter configurationAdapter;
    @Autowired private UserAnalyticsUsageRepository usageRepository;
    @Autowired private AnalyticsConfigurationRepository configurationRepository;

    private static final String DEALER = "dealer-1";
    private static final String OTHER = "dealer-2";

    @BeforeEach
    void setUp() {
        usageRepository.deleteAll();
        configurationRepository.deleteAll();
    }

    private void usage(String userId, String make, String model, String generation,
                       String month, String queriedAt) {
        usageRepository.save(UserAnalyticsUsageEntity.builder()
                .userId(userId)
                .make(make)
                .model(model)
                .generation(generation)
                .usageMonth(month)
                .queriedAt(Instant.parse(queriedAt))
                .queryFingerprint("fp-" + make + model + queriedAt)
                .build());
    }

    private void configuration(String userId, String name) {
        Instant now = Instant.now();
        configurationRepository.save(AnalyticsConfigurationEntity.builder()
                .userId(userId)
                .configurationName(name)
                .make("BMW")
                .model("320d")
                .generation("F30")
                .createdAt(now)
                .updatedAt(now)
                .build());
    }

    @Test
    void aggregatesRepeatedQueriesIntoOneRowPerModel() {
        usage(DEALER, "BMW", "320d", "F30", "2026-07", "2026-07-14T09:11:00Z");
        usage(DEALER, "BMW", "320d", "F30", "2026-07", "2026-07-15T10:00:00Z");

        List<DealerSearchSummary> searches = usageAdapter.findSearchSummaries(DEALER, null);

        assertEquals(1, searches.size());
        DealerSearchSummary summary = searches.get(0);
        assertEquals("BMW", summary.make());
        assertEquals("320d", summary.model());
        assertEquals("F30", summary.generation());
        assertEquals(2L, summary.searchCount());
        assertEquals(Instant.parse("2026-07-15T10:00:00Z"), summary.lastQueriedAt());
    }

    @Test
    void separatesRowsByGeneration() {
        usage(DEALER, "BMW", "320d", "F30", "2026-07", "2026-07-14T09:11:00Z");
        usage(DEALER, "BMW", "320d", "F31", "2026-07", "2026-07-14T09:12:00Z");

        List<DealerSearchSummary> searches = usageAdapter.findSearchSummaries(DEALER, null);

        assertEquals(2, searches.size());
        assertTrue(searches.stream().allMatch(s -> s.searchCount() == 1L));
    }

    @Test
    void ordersSearchesByMostRecentlyQueried() {
        usage(DEALER, "Audi", "A4", "B9", "2026-06", "2026-06-02T08:00:00Z");
        usage(DEALER, "BMW", "320d", "F30", "2026-07", "2026-07-15T10:00:00Z");
        usage(DEALER, "VW", "Golf", "MK7", "2026-05", "2026-05-01T08:00:00Z");

        List<DealerSearchSummary> searches = usageAdapter.findSearchSummaries(DEALER, null);

        assertEquals(List.of("BMW", "Audi", "VW"),
                searches.stream().map(DealerSearchSummary::make).toList());
    }

    @Test
    void nullMonthCoversAllTimeAndMonthNarrowsIt() {
        usage(DEALER, "BMW", "320d", "F30", "2026-07", "2026-07-15T10:00:00Z");
        usage(DEALER, "Audi", "A4", "B9", "2026-06", "2026-06-02T08:00:00Z");

        assertEquals(2, usageAdapter.findSearchSummaries(DEALER, null).size());

        List<DealerSearchSummary> july = usageAdapter.findSearchSummaries(DEALER, YearMonth.of(2026, 7));
        assertEquals(1, july.size());
        assertEquals("BMW", july.get(0).make());
    }

    @Test
    void searchSummariesAreScopedToOneDealer() {
        usage(DEALER, "BMW", "320d", "F30", "2026-07", "2026-07-15T10:00:00Z");
        usage(OTHER, "Audi", "A4", "B9", "2026-07", "2026-07-15T11:00:00Z");

        List<DealerSearchSummary> searches = usageAdapter.findSearchSummaries(DEALER, null);

        assertEquals(1, searches.size());
        assertEquals("BMW", searches.get(0).make());
    }

    @Test
    void searchSummariesAreEmptyForDealerWithNoUsage() {
        assertTrue(usageAdapter.findSearchSummaries("nobody", null).isEmpty());
    }

    @Test
    void countsSearchesPerDealerAcrossMonths() {
        usage(DEALER, "BMW", "320d", "F30", "2026-07", "2026-07-14T09:11:00Z");
        usage(DEALER, "BMW", "320d", "F30", "2026-07", "2026-07-15T10:00:00Z");
        usage(DEALER, "Audi", "A4", "B9", "2026-06", "2026-06-02T08:00:00Z");
        usage(OTHER, "VW", "Golf", "MK7", "2026-07", "2026-07-01T08:00:00Z");

        Map<String, Long> counts = usageAdapter.countSearchesByUser();

        assertEquals(3L, counts.get(DEALER));
        assertEquals(1L, counts.get(OTHER));
    }

    @Test
    void countsConfigurationsPerDealerAndOmitsDealersWithNone() {
        configuration(DEALER, "BMW 320d F30");
        configuration(DEALER, "Audi A4 B9");
        configuration(OTHER, "VW Golf MK7");

        Map<String, Long> counts = configurationAdapter.countByUser();

        assertEquals(2L, counts.get(DEALER));
        assertEquals(1L, counts.get(OTHER));
        assertNull(counts.get("dealer-with-nothing"));
    }
}
