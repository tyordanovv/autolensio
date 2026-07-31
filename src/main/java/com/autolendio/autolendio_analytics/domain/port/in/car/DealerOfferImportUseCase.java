package com.autolendio.autolendio_analytics.domain.port.in.car;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportStatusView;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportedOfferView;

import java.util.List;

public interface DealerOfferImportUseCase {

    /**
     * Starts a storefront import in the background and returns immediately.
     *
     * @throws com.autolendio.autolendio_analytics.domain.exception.car.ImportAlreadyRunningException
     *         an import for this dealer is already scanning or importing
     */
    DealerImportStatusView startImport(String userId, String storefrontUrl);

    /** Status of this dealer's most recent import, or {@link DealerImportStatusView#none()}. */
    DealerImportStatusView getImportStatus(String userId);

    List<DealerImportedOfferView> getImportedOffers(String userId);

    /**
     * Sets (or clears, with {@code null}) this dealer's private acquisition-cost note on one of
     * their imported offers. Purely a dealer-owned annotation on top of a scraper-owned row — it
     * never affects, and is never affected by, re-running the import.
     *
     * @throws com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException
     *         no imported offer with this id belongs to this dealer
     */
    DealerImportedOfferView setPurchasePrice(String userId, Long id, Integer purchasePrice);

    /**
     * Forces a fresh detail-page fetch for one already-known imported offer, for when its
     * price/km/status looks stale or wrong — the offer's model may have no scrape_endpoints row for
     * the nightly job to ever revisit, so this is otherwise only refreshed by re-running the whole
     * storefront import.
     *
     * @throws com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException
     *         no imported offer with this id belongs to this dealer
     * @throws IllegalArgumentException the offer has no listing URL to refresh from
     * @throws com.autolendio.autolendio_analytics.domain.exception.system.ScraperUnavailableException
     *         the scraper is unreachable, or the refresh itself failed
     */
    DealerImportedOfferView refreshOffer(String userId, Long id);
}
