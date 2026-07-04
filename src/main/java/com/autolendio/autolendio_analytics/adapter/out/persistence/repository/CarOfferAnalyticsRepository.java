package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarOfferEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.Activity90dProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.PriceDistributionProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.SoldPerformanceProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model.InventoryTrapProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model.SoldCarRawProjection;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CarOfferAnalyticsRepository extends JpaRepository<CarOfferEntity, Long> {
    Page<CarOfferEntity> findByAllWheelDriveIsNull(Pageable pageable);

    @Query(value = """
        SELECT
          make,
          model,
          computed_generation AS computedGeneration,
          COUNT(*) AS soldUnits,
          ROUND(AVG(updated_at::date - listing_created_at)) AS avgDaysToSell
        FROM car_offers
        WHERE is_for_sale = false
          AND listing_created_at IS NOT NULL
          AND computed_generation IS NOT NULL
        GROUP BY make, model, computed_generation
        HAVING COUNT(*) >= 5
        ORDER BY avgDaysToSell
        """,
            nativeQuery = true)
    List<SoldPerformanceProjection> findSoldPerformance();

    @Query(value = """
        SELECT
          make,
          model,
          computed_generation AS computedGeneration,
          SUM(CASE WHEN is_for_sale THEN 1 ELSE 0 END) AS active,
          SUM(CASE WHEN NOT is_for_sale THEN 1 ELSE 0 END) AS soldLast90d
        FROM car_offers
        WHERE listing_created_at >= CURRENT_DATE - INTERVAL '90 days'
          AND computed_generation IS NOT NULL
        GROUP BY make, model, computed_generation
        """,
            nativeQuery = true)
    List<Activity90dProjection> findActivityLast90Days();

    @Query(value = """
        SELECT
          make,
          model,
          computed_generation AS computedGeneration,
          PERCENTILE_CONT(0.25) WITHIN GROUP (ORDER BY price) AS p25,
          PERCENTILE_CONT(0.5)  WITHIN GROUP (ORDER BY price) AS median,
          PERCENTILE_CONT(0.75) WITHIN GROUP (ORDER BY price) AS p75
        FROM (
          SELECT
            make,
            model,
            computed_generation,
            (prices->-1->>'price')::NUMERIC AS price
          FROM car_offers
          WHERE is_for_sale = false
            AND prices IS NOT NULL
            AND jsonb_array_length(prices) > 0
            AND computed_generation IS NOT NULL
        ) t
        GROUP BY make, model, computed_generation
        """,
            nativeQuery = true)
    List<PriceDistributionProjection> findPriceDistribution();

    @Query(value = """
        SELECT
          make,
          model,
          computed_generation AS computedGeneration,
          COUNT(*) FILTER (WHERE is_for_sale) AS active,
          ROUND(AVG(updated_at::date - listing_created_at)) FILTER (WHERE NOT is_for_sale) AS avgDaysToSell
        FROM car_offers
        GROUP BY make, model, computed_generation
        HAVING COUNT(*) FILTER (WHERE is_for_sale) >= 10
           AND AVG(updated_at::date - listing_created_at) FILTER (WHERE NOT is_for_sale) > 45
        """, nativeQuery = true)
    List<InventoryTrapProjection> findInventoryTraps();

    @Query(value = """
        SELECT
            co.engine,
            co.gearbox,
            co.km,
            (co.prices->-1->>'price')::NUMERIC AS lastPrice,
            co.listing_created_at AS listingCreatedAt,
            co.updated_at::date AS soldDate
        FROM car_offers co
        WHERE co.make = :#{#filter.make}
          AND co.model = :#{#filter.model}
          AND (CAST(:#{#filter.generation} AS TEXT) IS NULL OR co.computed_generation = :#{#filter.generation})
          AND (CAST(:#{#filter.minPs} AS INTEGER) IS NULL OR co.ps >= :#{#filter.minPs})
          AND (CAST(:#{#filter.maxPs} AS INTEGER) IS NULL OR co.ps <= :#{#filter.maxPs})
          AND (CAST(:#{#filter.minYear} AS INTEGER) IS NULL OR co.computed_year >= :#{#filter.minYear})
          AND (CAST(:#{#filter.maxYear} AS INTEGER) IS NULL OR co.computed_year <= :#{#filter.maxYear})
          AND (CAST(:#{#filter.minKm} AS INTEGER) IS NULL OR co.km >= :#{#filter.minKm})
          AND (CAST(:#{#filter.maxKm} AS INTEGER) IS NULL OR co.km <= :#{#filter.maxKm})
          AND (CAST(:#{#filter.engine} AS TEXT) IS NULL OR co.engine = :#{#filter.engine})
          AND co.is_for_sale = false
        """, nativeQuery = true)
    List<SoldCarRawProjection> findSoldOffers(@Param("filter") CarOfferFilterQuery filter);
}
