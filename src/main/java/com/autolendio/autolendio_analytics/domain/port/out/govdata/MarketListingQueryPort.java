package com.autolendio.autolendio_analytics.domain.port.out.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.ListingObservation;
import com.autolendio.autolendio_analytics.application.dto.govdata.ScrapeScope;

import java.time.LocalDate;
import java.util.List;

/** The mobile.bg side of market signals: listings of catalog models and what the scraper covers. */
public interface MarketListingQueryPort {

    /**
     * Every listing of an active catalog model created before {@code asOf}, as it stood on that date. For a past
     * date the state is reconstructed from {@code delisted_at}: a car delisted after {@code asOf} was still live.
     * Closed rows without a delist date and sub-two-day "sales" (delete-and-repost bumps) are left out, as are
     * rows with an implausible price, mileage or year. Make/model use the catalog's canonical casing.
     */
    List<ListingObservation> listingObservations(LocalDate asOf);

    /** One row per catalog model with an active scrape endpoint. */
    List<ScrapeScope> scrapeScopes();
}
