package com.autolendio.autolendio_analytics.domain.port.out.car;

public interface CarOfferStandardizationPort {
    /**
     * Sets the 4x4, new-import and damaged flags of one batch of listings written without them
     * (by a scraper older than V49) and empties the equipment lists and the other columns V49
     * emptied. Returns how many rows it updated.
     */
    int extractListingFlags(int batchSize);
    int standardizeMakeCasing(int batchSize);
    int standardizeModelCasing(int batchSize);
}
