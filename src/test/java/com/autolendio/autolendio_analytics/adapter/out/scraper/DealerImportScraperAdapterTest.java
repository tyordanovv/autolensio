package com.autolendio.autolendio_analytics.adapter.out.scraper;

import com.autolendio.autolendio_analytics.domain.exception.system.ScraperUnavailableException;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort.OfferImportOutcome;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort.OfferImportStatus;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort.StorefrontListing;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort.StorefrontScan;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class DealerImportScraperAdapterTest {

    private MockRestServiceServer server;
    private DealerImportScraperAdapter adapter;

    @BeforeEach
    void setUp() {
        var restClientBuilder = RestClient.builder().baseUrl("http://localhost:8080");
        server = MockRestServiceServer.bindTo(restClientBuilder).build();
        adapter = new DealerImportScraperAdapter(restClientBuilder);
    }

    // ── /storefront/scan ────────────────────────────────────────────────────

    @Test
    void shouldScanStorefrontAndMapListings() {
        server.expect(requestTo("http://localhost:8080/storefront/scan"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andExpect(jsonPath("$.url").value("https://chaikacars2026.mobile.bg"))
                .andRespond(withSuccess("""
                        {
                          "storefront_url": "https://chaikacars2026.mobile.bg",
                          "pages": 1,
                          "truncated": false,
                          "listings": [
                            {"platform_id": "123", "url": "https://x/obiava-123", "title": "BMW X3",
                             "price_eur": 15200.0, "km": 165000, "photo_url": "https://x/123.webp"}
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        StorefrontScan scan = adapter.scan("https://chaikacars2026.mobile.bg");

        assertEquals("https://chaikacars2026.mobile.bg", scan.storefrontUrl());
        assertEquals(1, scan.pages());
        assertFalse(scan.truncated());
        assertEquals(1, scan.listings().size());

        StorefrontListing listing = scan.listings().getFirst();
        assertEquals("123", listing.platformId());
        assertEquals("BMW X3", listing.title());
        assertEquals(new BigDecimal("15200.0"), listing.priceEur());
        assertEquals(165000, listing.km());
        assertEquals("https://x/123.webp", listing.photoUrl());
        assertFalse(listing.reserved());
        // no 'complete' from a scraper that predates it: falls back to !truncated
        assertTrue(scan.complete());
    }

    @Test
    void shouldMapReservedListingsAndAnIncompleteScan() {
        server.expect(requestTo("http://localhost:8080/storefront/scan"))
                .andRespond(withSuccess("""
                        {
                          "storefront_url": "https://autotrade95.mobile.bg",
                          "pages": 2,
                          "truncated": false,
                          "complete": false,
                          "listings": [
                            {"platform_id": "11784235755537261", "url": "https://x/obiava-1", "title": "Peugeot 3008",
                             "price_eur": null, "km": 153186, "photo_url": null, "reserved": true}
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        StorefrontScan scan = adapter.scan("https://autotrade95.mobile.bg");

        assertFalse(scan.complete());
        assertTrue(scan.listings().getFirst().reserved());
        assertNull(scan.listings().getFirst().priceEur());
    }

    @Test
    void shouldTreatATruncatedScanFromAnOlderScraperAsIncomplete() {
        server.expect(requestTo("http://localhost:8080/storefront/scan"))
                .andRespond(withSuccess("""
                        {"storefront_url": "u", "pages": 30, "truncated": true, "listings": []}
                        """, MediaType.APPLICATION_JSON));

        assertFalse(adapter.scan("u").complete());
    }

    @Test
    void shouldThrowIllegalArgumentWhenScraperRejectsTheUrl() {
        server.expect(requestTo("http://localhost:8080/storefront/scan"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("""
                        {"error": "url must be a dealer storefront like https://<dealer>.mobile.bg"}
                        """).contentType(MediaType.APPLICATION_JSON));

        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> adapter.scan("https://not-mobile.bg"));

        assertEquals("url must be a dealer storefront like https://<dealer>.mobile.bg", thrown.getMessage());
    }

    @Test
    void shouldThrowUnavailableWhenScraperIsUnreachable() {
        server.expect(requestTo("http://localhost:8080/storefront/scan"))
                .andRespond(withException(new java.net.ConnectException("Connection refused")));

        assertThrows(ScraperUnavailableException.class,
                () -> adapter.scan("https://chaikacars2026.mobile.bg"));
    }

    @Test
    void shouldSendXAuthTokenHeaderWhenConfigured() {
        var restClientBuilder = RestClient.builder().baseUrl("http://localhost:8080")
                .defaultHeader("X-Auth-Token", "secret-token");
        MockRestServiceServer tokenServer = MockRestServiceServer.bindTo(restClientBuilder).build();
        DealerImportScraperAdapter tokenAdapter = new DealerImportScraperAdapter(restClientBuilder);

        tokenServer.expect(requestTo("http://localhost:8080/storefront/scan"))
                .andExpect(header("X-Auth-Token", "secret-token"))
                .andRespond(withSuccess("""
                        {"storefront_url": "u", "pages": 1, "truncated": false, "listings": []}
                        """, MediaType.APPLICATION_JSON));

        tokenAdapter.scan("u");
    }

    // ── /offers/import ──────────────────────────────────────────────────────

    @Test
    void shouldImportOffersAndMapOutcomes() {
        server.expect(requestTo("http://localhost:8080/offers/import"))
                .andExpect(jsonPath("$.listings[0].platform_id").value("123"))
                .andExpect(jsonPath("$.listings[0].reserved").value(false))
                .andRespond(withSuccess("""
                        {"results": [
                          {"platform_id": "123", "status": "created", "make": "BMW", "model": "X3"},
                          {"platform_id": "456", "status": "unmatched", "title": "Chevrolet Camaro"}
                        ]}
                        """, MediaType.APPLICATION_JSON));

        List<OfferImportOutcome> outcomes = adapter.importOffers(List.of(
                new StorefrontListing("123", "https://x/obiava-123", "BMW X3",
                        new BigDecimal("15200"), 165000, null, false)
        ));

        assertEquals(2, outcomes.size());
        assertEquals(OfferImportStatus.CREATED, outcomes.get(0).status());
        assertEquals("BMW", outcomes.get(0).make());
        assertEquals(OfferImportStatus.UNMATCHED, outcomes.get(1).status());
    }

    @Test
    void shouldMapUnknownOutcomeStatusToFailed() {
        server.expect(requestTo("http://localhost:8080/offers/import"))
                .andRespond(withSuccess("""
                        {"results": [{"platform_id": "123", "status": "something-new"}]}
                        """, MediaType.APPLICATION_JSON));

        List<OfferImportOutcome> outcomes = adapter.importOffers(List.of(
                new StorefrontListing("123", "https://x/obiava-123", "BMW X3", null, null, null, false)));

        assertEquals(OfferImportStatus.FAILED, outcomes.getFirst().status());
    }

    // ── /offers/mark-delisted ───────────────────────────────────────────────

    @Test
    void shouldReturnUpdatedPlatformIds() {
        server.expect(requestTo("http://localhost:8080/offers/mark-delisted"))
                .andExpect(jsonPath("$.platform_ids[0]").value("123"))
                .andRespond(withSuccess("""
                        {"updated": ["123"]}
                        """, MediaType.APPLICATION_JSON));

        List<String> updated = adapter.markDelisted(List.of("123", "456"));

        assertEquals(List.of("123"), updated);
    }

    @Test
    void shouldThrowUnavailableWhenTokenIsRejected() {
        server.expect(requestTo("http://localhost:8080/offers/mark-delisted"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("""
                        {"error": "unauthorized"}
                        """).contentType(MediaType.APPLICATION_JSON));

        assertThrows(ScraperUnavailableException.class, () -> adapter.markDelisted(List.of("123")));
    }

    // ── /offers/{id}/refresh ────────────────────────────────────────────────

    @Test
    void shouldRefreshOfferWithoutThrowingWhenStatusIsRefreshed() {
        server.expect(requestTo("http://localhost:8080/offers/123/refresh"))
                .andExpect(jsonPath("$.url").value("https://x/obiava-123"))
                .andExpect(jsonPath("$.make").value("BMW"))
                .andExpect(jsonPath("$.model").value("X3"))
                .andRespond(withSuccess("""
                        {"platform_id": "123", "status": "refreshed"}
                        """, MediaType.APPLICATION_JSON));

        adapter.refreshOffer("123", "https://x/obiava-123", "BMW", "X3");
    }

    @Test
    void shouldThrowUnavailableWhenRefreshOutcomeIsFailed() {
        server.expect(requestTo("http://localhost:8080/offers/123/refresh"))
                .andRespond(withSuccess("""
                        {"platform_id": "123", "status": "failed", "error": "detail page fetch failed"}
                        """, MediaType.APPLICATION_JSON));

        ScraperUnavailableException thrown = assertThrows(ScraperUnavailableException.class,
                () -> adapter.refreshOffer("123", "https://x/obiava-123", "BMW", "X3"));

        assertEquals("detail page fetch failed", thrown.getMessage());
    }

    @Test
    void shouldThrowUnavailableWhenRefreshScraperIsUnreachable() {
        server.expect(requestTo("http://localhost:8080/offers/123/refresh"))
                .andRespond(withException(new java.net.ConnectException("Connection refused")));

        assertThrows(ScraperUnavailableException.class,
                () -> adapter.refreshOffer("123", "https://x/obiava-123", "BMW", "X3"));
    }
}
