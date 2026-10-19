package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportPhase;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportStatusView;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportedOfferView;
import com.autolendio.autolendio_analytics.domain.exception.car.ImportAlreadyRunningException;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperUnavailableException;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarOfferCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarOfferLookupPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarOfferLookupPort.CarOfferRef;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerImportedOfferCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerImportedOfferQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerStorefrontCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort.OfferImportOutcome;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort.OfferImportStatus;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort.StorefrontListing;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort.StorefrontScan;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DealerOfferImportServiceTest {

    private final StorefrontScrapePort scrapePort = mock(StorefrontScrapePort.class);
    private final CarOfferLookupPort lookupPort = mock(CarOfferLookupPort.class);
    private final CarOfferCommandPort carOfferCommandPort = mock(CarOfferCommandPort.class);
    private final DealerImportedOfferCommandPort commandPort = mock(DealerImportedOfferCommandPort.class);
    private final DealerImportedOfferQueryPort queryPort = mock(DealerImportedOfferQueryPort.class);
    private final DealerStorefrontCommandPort storefrontCommandPort = mock(DealerStorefrontCommandPort.class);

    private DealerOfferImportService serviceWithSynchronousExecutor() {
        return new DealerOfferImportService(scrapePort, lookupPort, carOfferCommandPort, commandPort, queryPort,
                storefrontCommandPort, event -> { }, synchronousExecutor());
    }

    private static ExecutorService synchronousExecutor() {
        return new AbstractExecutorService() {
            @Override public void shutdown() {}
            @Override public List<Runnable> shutdownNow() { return List.of(); }
            @Override public boolean isShutdown() { return false; }
            @Override public boolean isTerminated() { return false; }
            @Override public boolean awaitTermination(long timeout, TimeUnit unit) { return true; }
            @Override public void execute(Runnable command) { command.run(); }
        };
    }

    private static StorefrontListing listing(String platformId) {
        return new StorefrontListing(platformId, "https://x/obiava-" + platformId, "BMW X3",
                new BigDecimal("15200"), 165000, "https://x/" + platformId + ".webp", false);
    }

    private static DealerImportedOfferView importedOfferView(Long id, String platformId, String offerUrl) {
        return new DealerImportedOfferView(id, 10L, platformId, "bmw", "X3", null,
                "G01", 2018, 165000, 190, "diesel", "automatic", false,
                new BigDecimal("15200"), true, null, null, null, offerUrl, null, Instant.now());
    }

    @Test
    void statusIsNoneBeforeAnyImportHasStarted() {
        DealerOfferImportService service = serviceWithSynchronousExecutor();

        assertEquals(DealerImportPhase.NONE, service.getImportStatus("user-1").status());
    }

    @Test
    void alreadyKnownOffersAreMappedWithoutCallingTheScraperImportEndpoint() {
        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of());
        when(scrapePort.scan("https://x.mobile.bg")).thenReturn(
                new StorefrontScan("https://x.mobile.bg", 1, false, true, List.of(listing("1"), listing("2"))));
        when(lookupPort.findByPlatformIds(Set.of("1", "2"))).thenReturn(List.of(
                new CarOfferRef(10L, "1", true), new CarOfferRef(20L, "2", true)));

        DealerOfferImportService service = serviceWithSynchronousExecutor();
        DealerImportStatusView status = service.startImport("user-1", "https://x.mobile.bg");

        assertEquals(DealerImportPhase.COMPLETED, status.status());
        assertEquals(2, status.totalListings());
        assertEquals(2, status.alreadyKnown());
        assertEquals(0, status.created());
        verify(scrapePort, never()).importOffers(any());
        verify(commandPort).upsert("user-1", 10L, listing("1").photoUrl(), listing("1").url());
        verify(commandPort).upsert("user-1", 20L, listing("2").photoUrl(), listing("2").url());
    }

    @Test
    void missingOffersAreFetchedInBatchesOfTenAndMappedWhenSuccessful() {
        List<StorefrontListing> listings = IntStream.rangeClosed(1, 11)
                .mapToObj(i -> listing(String.valueOf(i)))
                .toList();

        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of());
        when(scrapePort.scan("u")).thenReturn(new StorefrontScan("u", 1, false, true, listings));

        // The first lookup call dedupes the whole 11-listing scan (nothing known yet); every later
        // call is the post-import lookup for one batch's succeeded ids.
        when(lookupPort.findByPlatformIds(any())).thenAnswer(invocation -> {
            Collection<String> ids = invocation.getArgument(0);
            return ids.size() == 11
                    ? List.<CarOfferRef>of()
                    : ids.stream().map(id -> new CarOfferRef(Long.valueOf(id), id, true)).toList();
        });

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<StorefrontListing>> batchCaptor = ArgumentCaptor.forClass(List.class);
        when(scrapePort.importOffers(batchCaptor.capture())).thenAnswer(invocation -> {
            List<StorefrontListing> batch = invocation.getArgument(0);
            return batch.stream()
                    .map(l -> new OfferImportOutcome(l.platformId(), OfferImportStatus.CREATED, "BMW", "X3", null))
                    .toList();
        });

        DealerOfferImportService service = serviceWithSynchronousExecutor();
        DealerImportStatusView status = service.startImport("user-1", "u");

        assertEquals(DealerImportPhase.COMPLETED, status.status());
        assertEquals(0, status.alreadyKnown());
        assertEquals(11, status.created());
        assertEquals(List.of(10, 1), batchCaptor.getAllValues().stream().map(List::size).toList());
        verify(commandPort, times(11)).upsert(eq("user-1"), any(), any(), any());
    }

    @Test
    void unmatchedAndFailedOutcomesAreCountedSeparatelyFromCreated() {
        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of());
        when(scrapePort.scan(anyString())).thenReturn(new StorefrontScan("u", 1, false, true,
                List.of(listing("1"), listing("2"), listing("3"))));
        when(lookupPort.findByPlatformIds(any())).thenReturn(List.of());
        when(scrapePort.importOffers(any())).thenReturn(List.of(
                new OfferImportOutcome("1", OfferImportStatus.CREATED, "BMW", "X3", null),
                new OfferImportOutcome("2", OfferImportStatus.UNMATCHED, null, null, null),
                new OfferImportOutcome("3", OfferImportStatus.FAILED, null, null, "detail page unreachable")
        ));

        DealerOfferImportService service = serviceWithSynchronousExecutor();
        DealerImportStatusView status = service.startImport("user-1", "u");

        assertEquals(1, status.created());
        assertEquals(1, status.unmatched());
        assertEquals(1, status.failed());
    }

    @Test
    void offersMissingFromANewScanAreMarkedDelisted() {
        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of("1", "2", "3"));
        when(scrapePort.scan(anyString())).thenReturn(new StorefrontScan("u", 1, false, true, List.of(listing("1"))));
        when(lookupPort.findByPlatformIds(any())).thenReturn(List.of(new CarOfferRef(10L, "1", true)));
        when(scrapePort.markDelisted(any())).thenReturn(List.of("2", "3"));

        DealerOfferImportService service = serviceWithSynchronousExecutor();
        DealerImportStatusView status = service.startImport("user-1", "u");

        assertEquals(2, status.delisted());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(scrapePort).markDelisted(captor.capture());
        assertEquals(Set.of("2", "3"), Set.copyOf(captor.getValue()));
    }

    @Test
    void noOffersAreMarkedDelistedWhenNothingDisappeared() {
        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of("1"));
        when(scrapePort.scan(anyString())).thenReturn(new StorefrontScan("u", 1, false, true, List.of(listing("1"))));
        when(lookupPort.findByPlatformIds(any())).thenReturn(List.of(new CarOfferRef(10L, "1", true)));

        DealerOfferImportService service = serviceWithSynchronousExecutor();
        DealerImportStatusView status = service.startImport("user-1", "u");

        assertEquals(0, status.delisted());
        verify(scrapePort, never()).markDelisted(any());
    }

    @Test
    void failureDuringScanMarksTheImportFailedRatherThanThrowing() {
        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of());
        when(scrapePort.scan(anyString())).thenThrow(new ScraperUnavailableException("scraper down"));

        DealerOfferImportService service = serviceWithSynchronousExecutor();
        DealerImportStatusView status = service.startImport("user-1", "u");

        assertEquals(DealerImportPhase.FAILED, status.status());
        assertEquals("The import service is temporarily unavailable. Please try again later.", status.error());
    }

    @Test
    void successfulScanPersistsTheNormalizedStorefrontUrl() {
        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of());
        when(scrapePort.scan("https://chaikacars2026.mobile.bg")).thenReturn(
                new StorefrontScan("https://chaikacars2026.mobile.bg", 1, false, true, List.of()));

        DealerOfferImportService service = serviceWithSynchronousExecutor();
        service.startImport("user-1", "https://ChaikaCars2026.mobile.bg/");

        verify(scrapePort).scan("https://chaikacars2026.mobile.bg");
        verify(storefrontCommandPort).saveStorefrontUrl("user-1", "https://chaikacars2026.mobile.bg");
    }

    @Test
    void failedScanNeverRegistersTheStorefrontUrl() {
        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of());
        when(scrapePort.scan(anyString())).thenThrow(new ScraperUnavailableException("scraper down"));

        DealerOfferImportService service = serviceWithSynchronousExecutor();
        service.startImport("user-1", "https://x.mobile.bg");

        verify(storefrontCommandPort, never()).saveStorefrontUrl(any(), any());
    }

    @Test
    void alreadyKnownOffersGetTheDealerUrlStampedInBulk() {
        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of());
        when(scrapePort.scan("https://x.mobile.bg")).thenReturn(
                new StorefrontScan("https://x.mobile.bg", 1, false, true, List.of(listing("1"), listing("2"))));
        when(lookupPort.findByPlatformIds(Set.of("1", "2"))).thenReturn(List.of(
                new CarOfferRef(10L, "1", true), new CarOfferRef(20L, "2", true)));

        DealerOfferImportService service = serviceWithSynchronousExecutor();
        service.startImport("user-1", "https://x.mobile.bg");

        verify(carOfferCommandPort).stampDealerUrl("https://x.mobile.bg", Set.of("1", "2"));
    }

    @Test
    void freshlyImportedOffersGetTheDealerUrlStampedPerBatch() {
        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of());
        when(scrapePort.scan(anyString())).thenReturn(new StorefrontScan("https://x.mobile.bg", 1, false, true,
                List.of(listing("1"), listing("2"))));
        when(lookupPort.findByPlatformIds(Set.of("1", "2"))).thenReturn(List.of());
        when(scrapePort.importOffers(any())).thenReturn(List.of(
                new OfferImportOutcome("1", OfferImportStatus.CREATED, "BMW", "X3", null),
                new OfferImportOutcome("2", OfferImportStatus.FAILED, null, null, "unreachable")
        ));
        when(lookupPort.findByPlatformIds(List.of("1"))).thenReturn(List.of(new CarOfferRef(10L, "1", true)));

        DealerOfferImportService service = serviceWithSynchronousExecutor();
        service.startImport("user-1", "https://x.mobile.bg");

        verify(carOfferCommandPort).stampDealerUrl("https://x.mobile.bg", List.of("1"));
    }

    private static StorefrontListing reservedListing(String platformId) {
        // What a "капариран" card scans as: the badge, and "Запитване" where the price would be.
        return new StorefrontListing(platformId, "https://x/obiava-" + platformId, "BMW X3",
                null, 165000, "https://x/" + platformId + ".webp", true);
    }

    @Test
    void newReservedListingIsImportedAndCounted() {
        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of());
        when(scrapePort.scan(anyString())).thenReturn(new StorefrontScan("u", 1, false, true,
                List.of(reservedListing("1"), listing("2"))));
        when(lookupPort.findByPlatformIds(Set.of("1", "2"))).thenReturn(List.of());
        when(scrapePort.importOffers(any())).thenReturn(List.of(
                new OfferImportOutcome("1", OfferImportStatus.CREATED, "BMW", "X3", null),
                new OfferImportOutcome("2", OfferImportStatus.CREATED, "BMW", "X3", null)));
        when(lookupPort.findByPlatformIds(List.of("1", "2"))).thenReturn(List.of(
                new CarOfferRef(10L, "1", false), new CarOfferRef(20L, "2", true)));

        DealerImportStatusView status = serviceWithSynchronousExecutor().startImport("user-1", "u");

        assertEquals(2, status.created());
        assertEquals(1, status.reserved());
        verify(commandPort).upsert("user-1", 10L, reservedListing("1").photoUrl(), reservedListing("1").url());
    }

    @Test
    void knownOpenOfferNowReservedIsSentToTheScraperToBeClosedWithoutBeingCountedTwice() {
        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of("1"));
        when(scrapePort.scan(anyString())).thenReturn(new StorefrontScan("u", 1, false, true,
                List.of(reservedListing("1"))));
        when(lookupPort.findByPlatformIds(Set.of("1"))).thenReturn(List.of(new CarOfferRef(10L, "1", true)));
        when(scrapePort.importOffers(any())).thenReturn(List.of(
                new OfferImportOutcome("1", OfferImportStatus.EXISTING, "BMW", "X3", null)));

        DealerImportStatusView status = serviceWithSynchronousExecutor().startImport("user-1", "u");

        verify(scrapePort).importOffers(List.of(reservedListing("1")));
        assertEquals(1, status.alreadyKnown());
        assertEquals(0, status.created());
        // mapped up front, so a title the scraper can't match can never lose it
        verify(commandPort, times(1)).upsert(eq("user-1"), eq(10L), any(), any());
    }

    @Test
    void knownOfferAlreadyClosedAsReservedIsNotSentAgain() {
        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of());
        when(scrapePort.scan(anyString())).thenReturn(new StorefrontScan("u", 1, false, true,
                List.of(reservedListing("1"))));
        when(lookupPort.findByPlatformIds(Set.of("1"))).thenReturn(List.of(new CarOfferRef(10L, "1", false)));

        DealerImportStatusView status = serviceWithSynchronousExecutor().startImport("user-1", "u");

        verify(scrapePort, never()).importOffers(any());
        assertEquals(1, status.reserved());
    }

    @Test
    void incompleteScanMarksNothingDelisted() {
        // page 2 failed to load: "2" and "3" are missing from the scan, not from the storefront
        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of("1", "2", "3"));
        when(scrapePort.scan(anyString())).thenReturn(new StorefrontScan("u", 2, false, false, List.of(listing("1"))));
        when(lookupPort.findByPlatformIds(any())).thenReturn(List.of(new CarOfferRef(10L, "1", true)));

        DealerImportStatusView status = serviceWithSynchronousExecutor().startImport("user-1", "u");

        assertEquals(DealerImportPhase.COMPLETED, status.status());
        assertTrue(status.incompleteScan());
        assertEquals(0, status.delisted());
        verify(scrapePort, never()).markDelisted(any());
    }

    // Uses a real background executor (not the synchronous test seam) because the whole point is to
    // observe the guard while the first import is still in flight.
    @Test
    void secondImportIsRejectedWhileFirstIsRunning() throws InterruptedException {
        CountDownLatch scanStarted = new CountDownLatch(1);
        CountDownLatch releaseScan = new CountDownLatch(1);

        when(queryPort.findActivePlatformIds("user-1")).thenReturn(List.of());
        when(scrapePort.scan(anyString())).thenAnswer(invocation -> {
            scanStarted.countDown();
            releaseScan.await();
            return new StorefrontScan("u", 1, false, true, List.of());
        });

        ExecutorService realExecutor = Executors.newSingleThreadExecutor();
        DealerOfferImportService service = new DealerOfferImportService(
                scrapePort, lookupPort, carOfferCommandPort, commandPort, queryPort, storefrontCommandPort, event -> { },
                realExecutor);

        service.startImport("user-1", "u");
        assertTrue(scanStarted.await(2, TimeUnit.SECONDS));

        assertThrows(ImportAlreadyRunningException.class, () -> service.startImport("user-1", "u"));

        releaseScan.countDown();
        realExecutor.shutdown();
        assertTrue(realExecutor.awaitTermination(2, TimeUnit.SECONDS));
    }

    @Test
    void refreshOfferCallsScraperWithThePlatformIdUrlMakeAndModelFromTheExistingRow() {
        DealerOfferImportService service = serviceWithSynchronousExecutor();
        when(queryPort.findById("user-1", 1L))
                .thenReturn(Optional.of(importedOfferView(1L, "123", "https://x/obiava-123")));

        service.refreshOffer("user-1", 1L);

        verify(scrapePort).refreshOffer("123", "https://x/obiava-123", "bmw", "X3");
    }

    @Test
    void refreshOfferReturnsTheFreshViewReadAfterTheScraperCall() {
        DealerOfferImportService service = serviceWithSynchronousExecutor();
        DealerImportedOfferView stale = importedOfferView(1L, "123", "https://x/obiava-123");
        DealerImportedOfferView fresh = importedOfferView(1L, "123", "https://x/obiava-123");
        when(queryPort.findById("user-1", 1L)).thenReturn(Optional.of(stale), Optional.of(fresh));

        DealerImportedOfferView result = service.refreshOffer("user-1", 1L);

        assertSame(fresh, result);
    }

    @Test
    void refreshOfferThrowsNotFoundWhenTheOfferDoesNotBelongToThisDealer() {
        DealerOfferImportService service = serviceWithSynchronousExecutor();
        when(queryPort.findById("user-1", 1L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.refreshOffer("user-1", 1L));
        verify(scrapePort, never()).refreshOffer(any(), any(), any(), any());
    }

    @Test
    void refreshOfferThrowsWhenTheOfferHasNoListingUrl() {
        DealerOfferImportService service = serviceWithSynchronousExecutor();
        when(queryPort.findById("user-1", 1L)).thenReturn(Optional.of(importedOfferView(1L, "123", null)));

        assertThrows(IllegalArgumentException.class, () -> service.refreshOffer("user-1", 1L));
        verify(scrapePort, never()).refreshOffer(any(), any(), any(), any());
    }
}
