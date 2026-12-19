package com.autolendio.autolendio_analytics.adapter.out.persistence.entity;

import com.autolendio.autolendio_analytics.adapter.out.persistence.converter.PriceHistoryJsonConverter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.json.PriceHistoryJson;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnTransformer;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "car_offers",
        indexes = {
                @Index(name = "idx_platform_id", columnList = "platform_id"),
                @Index(name = "idx_make_model", columnList = "make, model"),
                @Index(name = "idx_listing_date", columnList = "listing_created_at")
        })
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class CarOfferEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "platform_id", unique = true, nullable = false)
    private String platformId;

    @Column(nullable = false)
    private String make;

    @Column(nullable = false)
    private String model;

    private String name;

    private Integer ps;

    private String engine;

    private String gearbox;

    private Integer km;

    @Column(name = "listing_created_at")
    private LocalDate listingCreatedAt;

    @Builder.Default
    @Convert(converter = PriceHistoryJsonConverter.class)
    @Column(name = "prices", columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private List<PriceHistoryJson> prices = List.of();

    @Column(name = "is_for_sale")
    private Boolean isForSale;

    // Set by the scraper when is_for_sale flips true->false, cleared on revive.
    // The analytics app never writes this column.
    @Column(name = "delisted_at")
    private LocalDate delistedAt;

    // The three flags kept from the listing's equipment lists (V49), set by the scraper. Damaged
    // cars are left out of every price and days-to-sell statistic.
    @Column(name = "all_wheel_drive")
    private Boolean allWheelDrive;

    @Column(name = "new_import")
    private Boolean newImport;

    private Boolean damaged;

    // Dealer identity from the detail page's div.dealer block, written by the scraper
    // (all three) or stamped by a dealer storefront import (dealer_url only). NULL for
    // private sellers and rows scraped before these columns existed.
    @Column(name = "dealer_url")
    private String dealerUrl;

    @Column(name = "dealer_name")
    private String dealerName;

    @Column(name = "dealer_location")
    private String dealerLocation;

    @Column(name = "computed_generation")
    private String computedGeneration; // TODO this should be reference to CarGenerationEntity in the future

    @Column(name = "computed_year")
    private Integer computedYear;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}