package com.autolendio.autolendio_analytics.domain.port.out;

public interface DealerImportedOfferCommandPort {

    /**
     * Creates or refreshes the mapping between a dealer and one of their imported car_offers rows.
     * A re-import of the same offer updates photoUrl/offerUrl rather than duplicating the row —
     * uniqueness is on (userId, carOfferId).
     */
    void upsert(String userId, Long carOfferId, String photoUrl, String offerUrl);
}
