package com.autolendio.autolendio_analytics.domain.port.out.car;

import java.util.Collection;

/**
 * The analytics app's only write into car_offers, a table otherwise owned by the scraper:
 * attributing offers to a dealer storefront. A storefront scan listing an offer is
 * authoritative proof of ownership, so imports can stamp rows the scraper ingested before
 * dealer capture existed (or before this dealer registered) without re-fetching anything.
 */
public interface CarOfferCommandPort {

    /** Returns the number of rows whose dealer_url actually changed. */
    int stampDealerUrl(String dealerUrl, Collection<String> platformIds);
}
