package com.autolendio.autolendio_analytics.domain.port.out.car;

import java.util.Collection;
import java.util.List;

/**
 * Looks up existing car_offers rows by marketplace platform id — the dedupe check a dealer
 * storefront import needs before deciding which listings the scraper must fetch.
 */
public interface CarOfferLookupPort {

    List<CarOfferRef> findByPlatformIds(Collection<String> platformIds);

    record CarOfferRef(Long id, String platformId, boolean forSale) {}
}
