package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.user.UserOnboardingProgressAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
@DataJpaTest
@Import(UserOnboardingProgressAdapter.class)
class UserOnboardingProgressIT {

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

    @Autowired private UserOnboardingProgressAdapter adapter;

    private static final String DEALER = "dealer-1";
    private static final String OTHER = "dealer-2";

    @Test
    void newUserHasNoCompletedTours() {
        assertTrue(adapter.findCompletedTourKeys(DEALER).isEmpty());
    }

    @Test
    void marksATourCompleteAndReportsIt() {
        adapter.markComplete(DEALER, "dashboard");

        assertEquals(Set.of("dashboard"), adapter.findCompletedTourKeys(DEALER));
    }

    @Test
    void completingTheSameTourTwiceStaysIdempotent() {
        adapter.markComplete(DEALER, "garage");
        adapter.markComplete(DEALER, "garage");

        assertEquals(Set.of("garage"), adapter.findCompletedTourKeys(DEALER));
    }

    @Test
    void tracksMultipleToursIndependently() {
        adapter.markComplete(DEALER, "dashboard");
        adapter.markComplete(DEALER, "search");

        assertEquals(Set.of("dashboard", "search"), adapter.findCompletedTourKeys(DEALER));
    }

    @Test
    void progressIsScopedToOneUser() {
        adapter.markComplete(DEALER, "dashboard");
        adapter.markComplete(OTHER, "garage");

        assertEquals(Set.of("dashboard"), adapter.findCompletedTourKeys(DEALER));
        assertEquals(Set.of("garage"), adapter.findCompletedTourKeys(OTHER));
    }
}
