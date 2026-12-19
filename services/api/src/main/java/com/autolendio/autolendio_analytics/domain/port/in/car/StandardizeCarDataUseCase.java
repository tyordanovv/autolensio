package com.autolendio.autolendio_analytics.domain.port.in.car;

public interface StandardizeCarDataUseCase {
    /** Gives every listing its 4x4, new-import and damaged flags (see {@code CarOfferStandardizationPort}). */
    void extractListingFlags();
    void standardizeMakeCasing();
    void standardizeModelCasing();
}
