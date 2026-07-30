package com.autolendio.autolendio_analytics.domain.port.out.car;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportedOfferView;

import java.util.List;
import java.util.Optional;

public interface DealerImportedOfferQueryPort {

    /** This dealer's imported offers, joined live to car_offers for current price/sold status. */
    List<DealerImportedOfferView> findByUserId(String userId);

    /** One imported offer, scoped to its owning dealer — empty if it doesn't exist or belongs to someone else. */
    Optional<DealerImportedOfferView> findById(String userId, Long id);

    /**
     * Platform ids of this dealer's imported offers that are still marked for sale. Used to detect,
     * on re-import, offers that disappeared from the storefront without ever being marked delisted
     * (e.g. because their make/model has no scrape_endpoints row for the nightly run to revisit).
     */
    List<String> findActivePlatformIds(String userId);
}
