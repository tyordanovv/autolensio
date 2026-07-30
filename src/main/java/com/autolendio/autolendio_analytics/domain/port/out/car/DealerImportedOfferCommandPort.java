package com.autolendio.autolendio_analytics.domain.port.out.car;

public interface DealerImportedOfferCommandPort {

    /**
     * Creates or refreshes the mapping between a dealer and one of their imported car_offers rows.
     * A re-import of the same offer updates photoUrl/offerUrl rather than duplicating the row —
     * uniqueness is on (userId, carOfferId).
     */
    void upsert(String userId, Long carOfferId, String photoUrl, String offerUrl);

    /**
     * Sets (or clears, with {@code null}) this dealer's private acquisition-cost note on one of
     * their imported offers. Scoped to the owning dealer in the same statement — never touched by
     * the import job.
     *
     * @return true if a row was updated (the offer exists and belongs to this dealer)
     */
    boolean updatePurchasePrice(String userId, Long id, Integer purchasePrice);
}
