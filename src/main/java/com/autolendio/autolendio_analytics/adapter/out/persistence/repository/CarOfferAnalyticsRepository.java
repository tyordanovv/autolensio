package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarOfferEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.Activity90dProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.PriceDistributionProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.SoldPerformanceProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model.*;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CarOfferAnalyticsRepository extends JpaRepository<CarOfferEntity, Long> {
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
        WITH filtered_offers AS (
            SELECT *,
                   (prices->-1->>'price')::NUMERIC AS last_price,
                   updated_at::date - listing_created_at AS days_to_sell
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
        )
        SELECT
          COALESCE(fo.engine, 'unknown') AS fuelType,
          COALESCE(fo.gearbox, 'unknown') AS gearbox,
          COUNT(*) AS listingsCount,
          ROUND(AVG(fo.last_price)) AS avgPrice,
          ROUND(AVG(fo.days_to_sell), 1) AS avgDaysOnMarket
        FROM filtered_offers fo
        WHERE fo.last_price IS NOT NULL
        GROUP BY fo.engine, fo.gearbox
        ORDER BY listingsCount DESC
        """, nativeQuery = true)
    List<FuelGearboxStatsProjection> findFuelGearboxStats(@Param("filter") CarOfferFilterQuery filter);

    @Query(value = """
        WITH filtered_offers AS (
            SELECT *,
                   (prices->-1->>'price')::NUMERIC AS last_price,
                   updated_at::date - listing_created_at AS days_to_sell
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
        )
        SELECT
          CASE
            WHEN fo.last_price < 2000 THEN '0-2k'
            WHEN fo.last_price < 3000 THEN '2-3k'
            WHEN fo.last_price < 4000 THEN '3-4k'
            WHEN fo.last_price < 5000 THEN '4-5k'
            WHEN fo.last_price < 6000 THEN '5-6k'
            WHEN fo.last_price < 7000 THEN '6-7k'
            WHEN fo.last_price < 8000 THEN '7-8k'
            WHEN fo.last_price < 9000 THEN '8-9k'
            WHEN fo.last_price < 10000 THEN '9-10k'
            WHEN fo.last_price < 12000 THEN '10-12k'
            WHEN fo.last_price < 14000 THEN '12-14k'
            WHEN fo.last_price < 16000 THEN '14-16k'
            WHEN fo.last_price < 18000 THEN '16-18k'
            WHEN fo.last_price < 20000 THEN '18-20k'
            WHEN fo.last_price < 25000 THEN '20-25k'
            WHEN fo.last_price < 30000 THEN '25-30k'
            WHEN fo.last_price < 35000 THEN '30-35k'
            WHEN fo.last_price < 40000 THEN '35-40k'
            WHEN fo.last_price < 45000 THEN '40-45k'
            WHEN fo.last_price < 50000 THEN '45-50k'
            ELSE '50k+'
          END AS priceBucket,
          COUNT(*) AS soldUnits,
          ROUND(AVG(fo.days_to_sell)) AS avgDaysToSell
        FROM filtered_offers fo
        WHERE fo.last_price IS NOT NULL
        GROUP BY priceBucket
        ORDER BY avgDaysToSell
        """, nativeQuery = true)
    List<PriceVelocityProjection> findVelocityByPriceBucket(@Param("filter") CarOfferFilterQuery filter);

    @Query(value = """
    WITH filtered_offers AS (
        SELECT *,
               updated_at::date - listing_created_at AS days_to_sell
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
          AND co.km IS NOT NULL
    )
    SELECT
      CASE
        WHEN fo.km < 10000 THEN '0-10k'
        WHEN fo.km < 20000 THEN '10-20k'
        WHEN fo.km < 30000 THEN '20-30k'
        WHEN fo.km < 40000 THEN '30-40k'
        WHEN fo.km < 50000 THEN '40-50k'
        WHEN fo.km < 60000 THEN '50-60k'
        WHEN fo.km < 70000 THEN '60-70k'
        WHEN fo.km < 80000 THEN '70-80k'
        WHEN fo.km < 90000 THEN '80-90k'
        WHEN fo.km < 100000 THEN '90-100k'
        WHEN fo.km < 120000 THEN '100-120k'
        WHEN fo.km < 140000 THEN '120-140k'
        WHEN fo.km < 160000 THEN '140-160k'
        WHEN fo.km < 180000 THEN '160-180k'
        WHEN fo.km < 200000 THEN '180-200k'
        WHEN fo.km < 250000 THEN '200-250k'
        ELSE '250k+'
      END AS mileageRange,
      COUNT(*) AS soldUnits,
      ROUND(AVG(fo.days_to_sell)) AS avgDaysToSell
    FROM filtered_offers fo
    GROUP BY mileageRange
    ORDER BY avgDaysToSell
    """, nativeQuery = true)
    List<MileageVelocityProjection> findVelocityByMileage(@Param("filter") CarOfferFilterQuery filter);

    @Query(value = """
    WITH filtered_offers AS (
        SELECT *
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
    )
    SELECT 
      fo.updated_at::date AS date,
      COUNT(*) AS soldUnits
    FROM filtered_offers fo
    GROUP BY fo.updated_at::date
    ORDER BY fo.updated_at::date
    """, nativeQuery = true)
    List<SoldUnitsTrendProjection> findSoldUnitsTrend(@Param("filter") CarOfferFilterQuery filter);
}