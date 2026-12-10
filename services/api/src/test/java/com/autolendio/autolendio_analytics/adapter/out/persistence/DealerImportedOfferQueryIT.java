package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.dealerimport.DealerImportedOfferQueryAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarOfferEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.json.PriceHistoryJson;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.DealerImportedOfferRepository;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserJpaRepository;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportedOfferView;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the spec columns the garage benchmark reads off an imported offer. These are a native
 * query with camelCase aliases mapped onto an interface projection — a mismatch compiles fine
 * and only shows up as a silently-null field at runtime, which downstream reads as "not enough
 * data" rather than as an error.
 */
@Testcontainers
@DataJpaTest
@Import(DealerImportedOfferQueryAdapter.class)
class DealerImportedOfferQueryIT {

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

    @Autowired private DealerImportedOfferQueryAdapter adapter;
    @Autowired private DealerImportedOfferRepository importedOfferRepository;
    @Autowired private CarOfferAnalyticsRepository carOfferRepository;
    @Autowired private UserJpaRepository userRepository;

    private static final String DEALER = "dealer-1";

    @BeforeEach
    void setUp() {
        importedOfferRepository.deleteAll();
        carOfferRepository.deleteAll();
        userRepository.deleteAll();
        userRepository.save(UserEntity.builder()
                .id(DEALER)
                .email("dealer@example.com")
                .firstName("Ivan")
                .lastName("Petrov")
                .passwordHash("hash")
                .country("BG")
                .isActive(true)
                .unsubscribeToken("token-" + DEALER)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build());
    }

    @Test
    void mapsTheFullCarOfferSpecOntoTheImportedOfferView() {
        Long carOfferId = carOffer("pid-1", true, LocalDate.of(2026, 7, 5), null);
        importedOfferRepository.upsert(DEALER, carOfferId, "https://x/photo.webp", "https://mobile.bg/x");

        List<DealerImportedOfferView> views = adapter.findByUserId(DEALER);

        assertEquals(1, views.size());
        DealerImportedOfferView view = views.get(0);
        assertEquals("bmw", view.make());
        assertEquals("3 Series", view.model());
        assertEquals("F30", view.generation());
        assertEquals(2016, view.year());
        assertEquals(168_000, view.km());
        assertEquals(190, view.ps());
        assertEquals("diesel", view.fuel());
        assertEquals("automatic", view.gearbox());
        assertEquals(Boolean.TRUE, view.allWheelDrive());
        assertEquals(0, new BigDecimal("23000").compareTo(view.lastPrice()));
        assertTrue(view.forSale());
        assertEquals(LocalDate.of(2026, 7, 5), view.listedAt());
        assertNull(view.delistedAt());
        assertEquals("https://x/photo.webp", view.photoUrl());
        assertEquals("https://mobile.bg/x", view.offerUrl());
    }

    @Test
    void carriesTheSameSpecOnTheSingleRowLookup() {
        Long carOfferId = carOffer("pid-2", false, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 6, 10));
        importedOfferRepository.upsert(DEALER, carOfferId, null, "https://mobile.bg/y");
        Long id = adapter.findByUserId(DEALER).get(0).id();

        DealerImportedOfferView view = adapter.findById(DEALER, id).orElseThrow();

        assertEquals("F30", view.generation());
        assertEquals(190, view.ps());
        assertEquals("diesel", view.fuel());
        assertEquals("automatic", view.gearbox());
        assertEquals(Boolean.TRUE, view.allWheelDrive());
        assertEquals(LocalDate.of(2026, 5, 1), view.listedAt());
        assertEquals(LocalDate.of(2026, 6, 10), view.delistedAt());
    }

    private Long carOffer(String platformId, boolean forSale, LocalDate listedAt, LocalDate delistedAt) {
        CarOfferEntity offer = CarOfferEntity.builder()
                .platformId(platformId)
                .make("bmw")
                .model("3 Series")
                .name("320d xDrive")
                .computedGeneration("F30")
                .computedYear(2016)
                .km(168_000)
                .ps(190)
                .engine("diesel")
                .gearbox("automatic")
                .allWheelDrive(true)
                .listingCreatedAt(listedAt)
                .delistedAt(delistedAt)
                .isForSale(forSale)
                .prices(List.of(new PriceHistoryJson(new BigDecimal("23000"), "2026-07-05")))
                .build();
        return carOfferRepository.save(offer).getId();
    }
}
