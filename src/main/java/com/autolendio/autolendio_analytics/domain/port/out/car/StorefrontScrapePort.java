package com.autolendio.autolendio_analytics.domain.port.out.car;

import java.math.BigDecimal;
import java.util.List;

/**
 * Drives the scraper's dealer storefront import endpoints ({@code /storefront/scan},
 * {@code /offers/import}, {@code /offers/mark-delisted}). Separate from {@link ScraperRunPort},
 * which drives the nightly-scheduler's manual run slot and its shared lock — none of these three
 * calls touch that lock, since each is a narrow, id-scoped read or upsert.
 */
public interface StorefrontScrapePort {

    /**
     * Paginates a dealer's storefront and returns its listings. Read-only — no car_offers writes
     * happen on the scraper side for a scan. {@link StorefrontScan#complete()} is false when the
     * scan is known to be missing listings (a page failed, or the storefront ran past the page
     * cap) — an offer absent from such a scan is not evidence it left the storefront.
     *
     * @throws com.autolendio.autolendio_analytics.domain.exception.system.ScraperUnavailableException the
     *         scraper is unreachable, rejects the URL as not a storefront, or cannot reach the
     *         storefront itself
     */
    StorefrontScan scan(String storefrontUrl);

    /**
     * Fetches detail pages and upserts a batch of listings into car_offers. The scraper resolves
     * make/model per listing from its title; listings whose title matches nothing are reported
     * {@link OfferImportStatus#UNMATCHED} rather than guessed at.
     */
    List<OfferImportOutcome> importOffers(List<StorefrontListing> listings);

    /**
     * Marks specific offers (by platform id) as no longer for sale — used when a re-scanned
     * storefront no longer lists something this dealer previously imported. Scoped to exactly the
     * ids given, unlike the nightly scraper's per-endpoint delist diff.
     *
     * @return the ids that were actually updated (existing rows only)
     */
    List<String> markDelisted(List<String> platformIds);

    /**
     * Forces a fresh detail-page fetch + upsert for one already-known offer, skipping the
     * title-based make/model resolution {@link #importOffers} does — the caller already knows both
     * from the offer's existing car_offers row, so there is nothing to re-match.
     *
     * @throws com.autolendio.autolendio_analytics.domain.exception.system.ScraperUnavailableException
     *         the scraper is unreachable, or the refresh itself failed (e.g. the detail page could
     *         not be fetched)
     */
    void refreshOffer(String platformId, String url, String make, String model);

    record StorefrontListing(
            String platformId,
            String url,
            String title,
            BigDecimal priceEur,
            Integer km,
            String photoUrl,
            // mobile.bg's "капариран" badge: a deposit was taken. The scraper records these as
            // sold at their last real price; the storefront shows "Запитване" instead of one.
            boolean reserved
    ) {}

    record StorefrontScan(
            String storefrontUrl,
            int pages,
            boolean truncated,
            boolean complete,
            List<StorefrontListing> listings
    ) {}

    record OfferImportOutcome(
            String platformId,
            OfferImportStatus status,
            String make,
            String model,
            String error
    ) {}

    enum OfferImportStatus {
        CREATED, EXISTING, UNMATCHED, FAILED;

        public static OfferImportStatus fromWire(String value) {
            if (value == null) {
                return FAILED;
            }
            try {
                return valueOf(value.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                return FAILED;
            }
        }
    }
}
