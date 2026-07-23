package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.DealerImportedOfferEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dealer.ImportedOfferProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DealerImportedOfferRepository extends JpaRepository<DealerImportedOfferEntity, Long> {

    /**
     * Creates the mapping, or refreshes photo_url/offer_url/updated_at on a re-import of the same
     * (userId, carOfferId) pair. A native upsert rather than find-then-save: it's one round trip and
     * race-safe against a concurrent import of the same offer.
     */
    @Modifying
    @Query(value = """
        INSERT INTO dealer_imported_offers (user_id, car_offer_id, photo_url, offer_url, source, created_at, updated_at)
        VALUES (:userId, :carOfferId, :photoUrl, :offerUrl, 'MOBILE_BG', NOW(), NOW())
        ON CONFLICT (user_id, car_offer_id)
        DO UPDATE SET photo_url = EXCLUDED.photo_url, offer_url = EXCLUDED.offer_url, updated_at = NOW()
        """, nativeQuery = true)
    void upsert(
            @Param("userId") String userId,
            @Param("carOfferId") Long carOfferId,
            @Param("photoUrl") String photoUrl,
            @Param("offerUrl") String offerUrl
    );

    /**
     * This dealer's imported offers joined live to car_offers — price/for-sale status always
     * reflect the current row, never a snapshot taken at import time.
     */
    @Query(value = """
        SELECT
            d.id AS id,
            d.car_offer_id AS carOfferId,
            co.platform_id AS platformId,
            co.make AS make,
            co.model AS model,
            co.name AS name,
            co.computed_year AS year,
            co.km AS km,
            (co.prices->-1->>'price')::NUMERIC AS lastPrice,
            co.is_for_sale AS forSale,
            co.delisted_at AS delistedAt,
            d.photo_url AS photoUrl,
            d.offer_url AS offerUrl,
            d.created_at AS importedAt
        FROM dealer_imported_offers d
        JOIN car_offers co ON co.id = d.car_offer_id
        WHERE d.user_id = :userId
        ORDER BY d.created_at DESC
        """, nativeQuery = true)
    List<ImportedOfferProjection> findByUserId(@Param("userId") String userId);

    /**
     * Platform ids of this dealer's imported offers still marked for sale — the "before" side of the
     * re-import diff that detects offers gone from the storefront.
     */
    @Query(value = """
        SELECT co.platform_id
        FROM dealer_imported_offers d
        JOIN car_offers co ON co.id = d.car_offer_id
        WHERE d.user_id = :userId AND co.is_for_sale = TRUE
        """, nativeQuery = true)
    List<String> findActivePlatformIds(@Param("userId") String userId);
}
