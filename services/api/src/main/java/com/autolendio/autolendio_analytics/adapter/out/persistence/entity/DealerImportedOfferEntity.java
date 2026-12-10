package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/**
 * Maps a dealer (user) to a car_offers row they imported from a marketplace storefront. Writes go
 * through {@code DealerImportedOfferRepository.upsert} (a native ON CONFLICT query), not through
 * this entity's save path — it exists mainly to give the repository its JpaRepository typing and a
 * home for the table's Flyway-managed columns.
 */
@Entity
@Table(
        name = "dealer_imported_offers",
        indexes = {
                @Index(name = "idx_dio_user_id", columnList = "user_id")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_dio_user_offer", columnNames = {"user_id", "car_offer_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DealerImportedOfferEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "car_offer_id", nullable = false)
    private Long carOfferId;

    @Column(name = "photo_url", length = 1024)
    private String photoUrl;

    @Column(name = "offer_url", length = 512)
    private String offerUrl;

    @Column(name = "purchase_price")
    private Integer purchasePrice;

    @Column(nullable = false, length = 50)
    private String source;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
