package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportPhase;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportStatusView;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportedOfferView;
import com.autolendio.autolendio_analytics.domain.exception.car.ImportAlreadyRunningException;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperUnavailableException;
import com.autolendio.autolendio_analytics.domain.model.car.DealerImportFinished;
import com.autolendio.autolendio_analytics.domain.model.car.StorefrontUrls;
import com.autolendio.autolendio_analytics.domain.port.in.car.DealerOfferImportUseCase;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarOfferCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarOfferLookupPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarOfferLookupPort.CarOfferRef;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerImportedOfferCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerImportedOfferQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerStorefrontCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort.OfferImportOutcome;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort.StorefrontListing;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort.StorefrontScan;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Orchestrates a dealer's storefront import: scan, dedupe against car_offers, fetch+persist the
 * missing offers via the scraper, then close out anything that disappeared from the storefront
 * since the last import.
 *
 * <p>Runs on a single background thread shared by every dealer — a manual, occasional action, not
 * something that needs concurrency, and serializing it is free politeness toward the storefront
 * being scraped. Job status is kept in memory only: every write here (car_offers upsert, mapping
 * upsert, mark-delisted) is independently idempotent, so a lost in-flight status on restart just
 * means the dealer re-runs the import and most of it comes back as "already known".
 */
@Service
@Slf4j
public class DealerOfferImportService implements DealerOfferImportUseCase {

    private static final int IMPORT_BATCH_SIZE = 10;

    private final StorefrontScrapePort scrapePort;
    private final CarOfferLookupPort carOfferLookupPort;
    private final CarOfferCommandPort carOfferCommandPort;
    private final DealerImportedOfferCommandPort commandPort;
    private final DealerImportedOfferQueryPort queryPort;
    private final DealerStorefrontCommandPort storefrontCommandPort;
    private final ApplicationEventPublisher eventPublisher;
    private final ExecutorService executor;

    private final ConcurrentHashMap<String, JobState> jobsByUser = new ConcurrentHashMap<>();

    // Explicit: the other constructor is a test seam (a directly-supplied executor, so tests can run
    // the import synchronously), so Spring must be told which one to inject through.
    @Autowired
    public DealerOfferImportService(
            StorefrontScrapePort scrapePort,
            CarOfferLookupPort carOfferLookupPort,
            CarOfferCommandPort carOfferCommandPort,
            DealerImportedOfferCommandPort commandPort,
            DealerImportedOfferQueryPort queryPort,
            DealerStorefrontCommandPort storefrontCommandPort,
            ApplicationEventPublisher eventPublisher
    ) {
        this(scrapePort, carOfferLookupPort, carOfferCommandPort, commandPort, queryPort, storefrontCommandPort,
                eventPublisher,
                Executors.newSingleThreadExecutor(runnable -> {
                    Thread thread = new Thread(runnable, "dealer-import-worker");
                    thread.setDaemon(true);
                    return thread;
                }));
    }

    DealerOfferImportService(
            StorefrontScrapePort scrapePort,
            CarOfferLookupPort carOfferLookupPort,
            CarOfferCommandPort carOfferCommandPort,
            DealerImportedOfferCommandPort commandPort,
            DealerImportedOfferQueryPort queryPort,
            DealerStorefrontCommandPort storefrontCommandPort,
            ApplicationEventPublisher eventPublisher,
            ExecutorService executor
    ) {
        this.scrapePort = scrapePort;
        this.carOfferLookupPort = carOfferLookupPort;
        this.carOfferCommandPort = carOfferCommandPort;
        this.commandPort = commandPort;
        this.queryPort = queryPort;
        this.storefrontCommandPort = storefrontCommandPort;
        this.eventPublisher = eventPublisher;
        this.executor = executor;
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }

    @Override
    public DealerImportStatusView startImport(String userId, String storefrontUrl) {
        // Normalized up front so every downstream write (users.storefront_url, dealer_url
        // stamping) uses the exact form the scraper's own normalizer produces — the two are
        // matched by string equality.
        String normalizedUrl = StorefrontUrls.normalize(storefrontUrl);

        JobState state = jobsByUser.compute(userId, (id, existing) -> {
            if (existing != null && existing.isActive()) {
                throw new ImportAlreadyRunningException();
            }
            return new JobState();
        });

        log.info("Dealer '{}' starting storefront import: {}", userId, normalizedUrl);
        executor.submit(() -> runImport(userId, normalizedUrl, state));

        return state.toView();
    }

    @Override
    public DealerImportStatusView getImportStatus(String userId) {
        JobState state = jobsByUser.get(userId);
        return state != null ? state.toView() : DealerImportStatusView.none();
    }

    @Override
    public List<DealerImportedOfferView> getImportedOffers(String userId) {
        return queryPort.findByUserId(userId);
    }

    @Override
    public DealerImportedOfferView setPurchasePrice(String userId, Long id, Integer purchasePrice) {
        boolean updated = commandPort.updatePurchasePrice(userId, id, purchasePrice);
        if (!updated) {
            throw new NotFoundException("Imported offer not found: " + id);
        }
        return queryPort.findById(userId, id)
                .orElseThrow(() -> new NotFoundException("Imported offer not found: " + id));
    }

    @Override
    public DealerImportedOfferView refreshOffer(String userId, Long id) {
        DealerImportedOfferView existing = queryPort.findById(userId, id)
                .orElseThrow(() -> new NotFoundException("Imported offer not found: " + id));

        if (existing.offerUrl() == null) {
            throw new IllegalArgumentException("This offer has no listing URL to refresh from");
        }

        log.info("Dealer '{}' refreshing imported offer '{}' (platform id '{}')",
                userId, id, existing.platformId());
        scrapePort.refreshOffer(existing.platformId(), existing.offerUrl(), existing.make(), existing.model());

        return queryPort.findById(userId, id)
                .orElseThrow(() -> new NotFoundException("Imported offer not found: " + id));
    }

    private void runImport(String userId, String storefrontUrl, JobState state) {
        try {
            state.phase = DealerImportPhase.SCANNING;
            List<String> previouslyActive = queryPort.findActivePlatformIds(userId);

            StorefrontScan scan = scrapePort.scan(storefrontUrl);
            state.totalListings = scan.listings().size();

            // Only after a successful scan: a URL that can't be scanned must never register
            // as the dealer's storefront, or the nightly auto-mapping would key on a typo.
            storefrontCommandPort.saveStorefrontUrl(userId, storefrontUrl);

            Set<String> scannedIds = scan.listings().stream()
                    .map(StorefrontListing::platformId)
                    .collect(Collectors.toSet());

            Map<String, CarOfferRef> knownByPlatformId = carOfferLookupPort.findByPlatformIds(scannedIds).stream()
                    .collect(Collectors.toMap(CarOfferRef::platformId, Function.identity()));

            // Backfill: rows the scraper ingested before dealer capture existed (or before
            // this dealer imported) get attributed in one bulk statement, no re-fetching.
            carOfferCommandPort.stampDealerUrl(storefrontUrl, knownByPlatformId.keySet());

            List<StorefrontListing> toFetch = new ArrayList<>();
            for (StorefrontListing listing : scan.listings()) {
                if (listing.reserved()) {
                    state.reserved++;
                }
                CarOfferRef known = knownByPlatformId.get(listing.platformId());
                if (known != null) {
                    commandPort.upsert(userId, known.id(), listing.photoUrl(), listing.url());
                    state.alreadyKnown++;
                    // Known but still open although the storefront shows it reserved: send it
                    // through the scraper's upsert too, which closes it as a sale — and dates
                    // the sale from its price history, which nothing on this side can see.
                    if (listing.reserved() && known.forSale()) {
                        toFetch.add(listing);
                    }
                } else {
                    toFetch.add(listing);
                }
            }

            state.phase = DealerImportPhase.IMPORTING;
            importMissingOffers(userId, storefrontUrl, toFetch, knownByPlatformId.keySet(), state);

            if (scan.complete()) {
                closeOutVanishedOffers(previouslyActive, scannedIds, state);
            } else {
                // A page that failed to load (or one past the page cap) would otherwise read as
                // every car on it having left the storefront — i.e. sold, in shared market data.
                state.incompleteScan = true;
                log.warn("Dealer '{}' storefront scan was incomplete ({} pages, truncated={}); "
                        + "skipping the delisting of offers missing from it", userId, scan.pages(), scan.truncated());
            }

            state.phase = DealerImportPhase.COMPLETED;
            log.info("Dealer '{}' storefront import completed: {} known, {} created, {} unmatched, "
                            + "{} failed, {} delisted, {} reserved",
                    userId, state.alreadyKnown, state.created, state.unmatched, state.failed, state.delisted,
                    state.reserved);
        } catch (Exception e) {
            log.error("Dealer '{}' storefront import failed: {}", userId, e.getMessage(), e);
            state.phase = DealerImportPhase.FAILED;
            state.error = userFacingError(e);
        } finally {
            state.finishedAt = Instant.now();
            publishFinished(userId, storefrontUrl, state);
        }
    }

    /** Failure-isolated: whoever listens (the lifecycle emails) must never break the import itself. */
    private void publishFinished(String userId, String storefrontUrl, JobState state) {
        try {
            eventPublisher.publishEvent(new DealerImportFinished(userId, storefrontUrl,
                    state.phase == DealerImportPhase.COMPLETED, state.totalListings, state.reserved,
                    state.incompleteScan, state.error));
        } catch (RuntimeException e) {
            log.warn("Dealer '{}' import-finished listeners failed: {}", userId, e.getMessage(), e);
        }
    }

    /**
     * The full exception (I/O errors, scraper HTTP status, stack trace) is already in the log above
     * for diagnosis. What lands in {@link JobState#error} goes straight to the dealer's browser, so
     * scraper-side failures — never something the dealer caused or can fix by changing their input —
     * get a generic message instead of leaking transport details.
     */
    private static String userFacingError(Exception e) {
        if (e instanceof ScraperUnavailableException) {
            return "The import service is temporarily unavailable. Please try again later.";
        }
        if (e instanceof IllegalArgumentException && e.getMessage() != null) {
            return e.getMessage();
        }
        return "The import could not be completed. Please try again later.";
    }

    /**
     * @param knownIds listings already mapped and counted before this ran — the ones here only
     *                 to be closed as reserved — so their outcomes are not counted a second time
     */
    private void importMissingOffers(String userId, String storefrontUrl, List<StorefrontListing> toFetch,
                                     Set<String> knownIds, JobState state) {
        for (List<StorefrontListing> batch : partition(toFetch, IMPORT_BATCH_SIZE)) {
            List<OfferImportOutcome> outcomes = scrapePort.importOffers(batch);
            Map<String, StorefrontListing> listingsById = batch.stream()
                    .collect(Collectors.toMap(StorefrontListing::platformId, Function.identity()));

            List<String> succeededIds = new ArrayList<>();
            for (OfferImportOutcome outcome : outcomes) {
                if (knownIds.contains(outcome.platformId())) {
                    continue;
                }
                switch (outcome.status()) {
                    case CREATED, EXISTING -> {
                        state.created++;
                        succeededIds.add(outcome.platformId());
                    }
                    case UNMATCHED -> state.unmatched++;
                    case FAILED -> state.failed++;
                }
            }

            if (!succeededIds.isEmpty()) {
                // Redundancy net: the scraper writes dealer_url itself when it parses the
                // detail page, but stamping here keeps attribution correct even against a
                // scraper version without dealer capture, and heals its parse failures.
                carOfferCommandPort.stampDealerUrl(storefrontUrl, succeededIds);
                carOfferLookupPort.findByPlatformIds(succeededIds).forEach(ref -> {
                    StorefrontListing listing = listingsById.get(ref.platformId());
                    commandPort.upsert(userId, ref.id(),
                            listing != null ? listing.photoUrl() : null,
                            listing != null ? listing.url() : null);
                });
            }
        }
    }

    /** Offers this dealer previously imported and were still for-sale, but no longer on the storefront. */
    private void closeOutVanishedOffers(List<String> previouslyActive, Set<String> scannedIds, JobState state) {
        Set<String> vanished = new HashSet<>(previouslyActive);
        vanished.removeAll(scannedIds);

        if (!vanished.isEmpty()) {
            List<String> delisted = scrapePort.markDelisted(new ArrayList<>(vanished));
            state.delisted = delisted.size();
        }
    }

    private static <T> List<List<T>> partition(List<T> items, int size) {
        List<List<T>> batches = new ArrayList<>();
        for (int i = 0; i < items.size(); i += size) {
            batches.add(items.subList(i, Math.min(i + size, items.size())));
        }
        return batches;
    }

    /** Mutable per-dealer job state; {@link #toView()} snapshots it into the immutable response DTO. */
    private static final class JobState {
        volatile DealerImportPhase phase = DealerImportPhase.SCANNING;
        volatile int totalListings;
        volatile int alreadyKnown;
        volatile int created;
        volatile int unmatched;
        volatile int failed;
        volatile int delisted;
        volatile int reserved;
        volatile boolean incompleteScan;
        final Instant startedAt = Instant.now();
        volatile Instant finishedAt;
        volatile String error;

        boolean isActive() {
            return phase == DealerImportPhase.SCANNING || phase == DealerImportPhase.IMPORTING;
        }

        DealerImportStatusView toView() {
            return DealerImportStatusView.builder()
                    .status(phase)
                    .totalListings(totalListings)
                    .alreadyKnown(alreadyKnown)
                    .created(created)
                    .unmatched(unmatched)
                    .failed(failed)
                    .delisted(delisted)
                    .reserved(reserved)
                    .incompleteScan(incompleteScan)
                    .startedAt(startedAt)
                    .finishedAt(finishedAt)
                    .error(error)
                    .build();
        }
    }
}
