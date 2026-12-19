package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarOfferEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.bestsellers.FastestMoverProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.bestsellers.LongStayerProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dashboard.DashboardOverviewProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dealer.DealerMarketCoverageProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dealer.DealerMarketRowProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dealer.RepostRateProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model.ActiveCarRawProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model.SoldCarRawProjection;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * All analytics SQL. Shared statistical-honesty rules (see CHANGES.md):
 * <ul>
 *   <li>sold-side aggregates are windowed on {@code delisted_at} (last 90 days), never on
 *       listing date — windowing on listing date drops slow sellers and biases
 *       days-to-sell down</li>
 *   <li>sold rows must have lived ≥ 2 days ({@code delisted_at - listing_created_at >= 2}):
 *       dealers delete-and-repost listings to bump them, and a 0–1 day "sale" is almost
 *       never a real sale. Full repost dedup needs a seller identity from the scraper and
 *       is a future task; this guard is the placeholder.</li>
 *   <li>{@code listing_created_at IS NOT NULL} everywhere, so row counts and day
 *       computations describe the same population</li>
 *   <li>days-to-sell comes only from sold listings; active listings supply price context
 *       (asking median) and are never staleness-filtered on updated_at — the scraper's
 *       NOOP path leaves updated_at untouched for stable-priced actives, while
 *       is_for_sale itself is refreshed on every successful daily scrape</li>
 *   <li>damaged cars ({@code damaged}: Катастрофирал or На части on the listing, V49) are left
 *       out of every price and days-to-sell statistic with {@code damaged IS NOT TRUE}. The
 *       dealer census and the repost check count them: they count listings, they don't price
 *       them</li>
 * </ul>
 */
@Repository
public interface CarOfferAnalyticsRepository extends JpaRepository<CarOfferEntity, Long> {

    /**
     * Sets the three listing flags from {@code car_extras}, the equipment lists, for one batch of
     * rows that don't have them yet, then empties {@code car_extras} and the other columns V49
     * emptied. Same labels as V49: "4x4" in any list, case-insensitive; "Нов внос"; "Катастрофирал"
     * or "На части". A flag is false when no list holds it, also when there are no lists because
     * the detail page could not be read.
     * <p>
     * Only a scraper deployed before V49 still writes rows without the flags (and with the
     * equipment lists and VINs this keeps out of the table). Once the scraper writes the flags
     * itself this finds nothing, and the migration that drops those columns removes it.
     * <p>
     * Deliberately a native bulk UPDATE and not an entity save: this job also touches
     * sold rows, and a JPA save would bump {@code updated_at} via {@code @UpdateTimestamp}.
     */
    @Modifying
    @Query(value = """
        UPDATE car_offers
        SET all_wheel_drive = EXISTS (
                SELECT 1
                FROM jsonb_each(CASE WHEN jsonb_typeof(car_offers.car_extras) = 'object' THEN car_offers.car_extras END) e,
                     jsonb_array_elements_text(CASE WHEN jsonb_typeof(e.value) = 'array' THEN e.value END) v(val)
                WHERE LOWER(v.val) = '4x4'),
            new_import = EXISTS (
                SELECT 1
                FROM jsonb_each(CASE WHEN jsonb_typeof(car_offers.car_extras) = 'object' THEN car_offers.car_extras END) e,
                     jsonb_array_elements_text(CASE WHEN jsonb_typeof(e.value) = 'array' THEN e.value END) v(val)
                WHERE v.val = 'Нов внос'),
            damaged = EXISTS (
                SELECT 1
                FROM jsonb_each(CASE WHEN jsonb_typeof(car_offers.car_extras) = 'object' THEN car_offers.car_extras END) e,
                     jsonb_array_elements_text(CASE WHEN jsonb_typeof(e.value) = 'array' THEN e.value END) v(val)
                WHERE v.val IN ('Катастрофирал', 'На части')),
            car_extras = NULL,
            vin = NULL,
            color = NULL,
            euro_standard = NULL,
            engine_size = NULL,
            category = NULL,
            produced = NULL,
            power_range = NULL
        WHERE id IN (
            SELECT id FROM car_offers
            WHERE all_wheel_drive IS NULL OR new_import IS NULL OR damaged IS NULL
            LIMIT :batchSize
        )
        """, nativeQuery = true)
    int extractListingFlagsBatch(@Param("batchSize") int batchSize);

    /**
     * Rewrites car_offers.make to match car_generations' canonical casing (e.g. scraper
     * "honda" -> "Honda"). The scraper is inconsistent about make casing, which both splits
     * a single make into duplicate dashboard rows (GROUP BY make is case-sensitive) and
     * breaks the generation detail page (car_generations validates the path in canonical
     * case, but the offer lookup then misses differently-cased rows entirely).
     */
    @Modifying
    @Query(value = """
        WITH canonical_make AS (
            SELECT DISTINCT ON (LOWER(make)) make AS canonical_make, LOWER(make) AS make_lower
            FROM car_generations
            ORDER BY LOWER(make), make
        ),
        mismatched AS (
            SELECT co.id, cm.canonical_make
            FROM car_offers co
            JOIN canonical_make cm ON LOWER(co.make) = cm.make_lower
            WHERE co.make <> cm.canonical_make
            LIMIT :batchSize
        )
        UPDATE car_offers
        SET make = mismatched.canonical_make
        FROM mismatched
        WHERE car_offers.id = mismatched.id
        """, nativeQuery = true)
    int standardizeMakeCasingBatch(@Param("batchSize") int batchSize);

    /**
     * Rewrites car_offers.model to match car_generations' canonical casing for the same
     * (make, model) pair (e.g. an endpoints.txt correction after initial scraping leaves
     * older rows on the stale casing, since the scraper's upsert never rewrites model on
     * existing rows). Same duplicate-dashboard-row / broken-detail-page mechanism as
     * standardizeMakeCasingBatch, one column over.
     */
    @Modifying
    @Query(value = """
        WITH canonical_model AS (
            SELECT DISTINCT ON (LOWER(make), LOWER(model))
                make AS canonical_make, model AS canonical_model,
                LOWER(make) AS make_lower, LOWER(model) AS model_lower
            FROM car_generations
            ORDER BY LOWER(make), LOWER(model), model
        ),
        mismatched AS (
            SELECT co.id, cm.canonical_model
            FROM car_offers co
            JOIN canonical_model cm
                ON LOWER(co.make) = cm.make_lower AND LOWER(co.model) = cm.model_lower
            WHERE co.model <> cm.canonical_model
            LIMIT :batchSize
        )
        UPDATE car_offers
        SET model = mismatched.canonical_model
        FROM mismatched
        WHERE car_offers.id = mismatched.id
        """, nativeQuery = true)
    int standardizeModelCasingBatch(@Param("batchSize") int batchSize);

    /**
     * One row per (make, model, computed_generation) — the single source for every
     * dashboard list (fastest sellers, inventory traps, volume leaders, price overview
     * are all frontend sorts/filters of this result).
     *
     * Restricted to generations flagged active in car_generations: a deactivated
     * generation is hidden from the public catalog, so its offers must also drop out
     * of every dashboard tab. The join is case-insensitive on make/model to survive
     * the known casing drift between the two tables; computed_generation is set by the
     * scraper straight from generation_name, so it matches exactly.
     */
    @Query(value = """
        SELECT
          make,
          model,
          computed_generation AS computedGeneration,
          COUNT(*) FILTER (WHERE is_active) AS activeCount,
          COUNT(*) FILTER (WHERE sold_valid) AS soldCount,
          PERCENTILE_CONT(0.5)  WITHIN GROUP (ORDER BY days_to_sell) FILTER (WHERE sold_valid) AS dtsMedian,
          PERCENTILE_CONT(0.25) WITHIN GROUP (ORDER BY days_to_sell) FILTER (WHERE sold_valid) AS dtsP25,
          PERCENTILE_CONT(0.75) WITHIN GROUP (ORDER BY days_to_sell) FILTER (WHERE sold_valid) AS dtsP75,
          PERCENTILE_CONT(0.25) WITHIN GROUP (ORDER BY last_price) FILTER (WHERE sold_valid) AS priceP25,
          PERCENTILE_CONT(0.5)  WITHIN GROUP (ORDER BY last_price) FILTER (WHERE sold_valid) AS priceMedian,
          PERCENTILE_CONT(0.75) WITHIN GROUP (ORDER BY last_price) FILTER (WHERE sold_valid) AS priceP75,
          PERCENTILE_CONT(0.5)  WITHIN GROUP (ORDER BY last_price) FILTER (WHERE is_active) AS askingMedian,
          ROUND(100.0 * COUNT(*) FILTER (WHERE is_active AND days_listed > :staleAfterDays)
                / NULLIF(COUNT(*) FILTER (WHERE is_active), 0)) AS staleSharePct
        FROM (
          SELECT
            make,
            model,
            computed_generation,
            COALESCE(is_for_sale, false) AS is_active,
            (NOT COALESCE(is_for_sale, true)
              AND delisted_at >= CURRENT_DATE - INTERVAL '90 days'
              AND (delisted_at - listing_created_at) >= 2) AS sold_valid,
            (delisted_at - listing_created_at) AS days_to_sell,
            (CURRENT_DATE - listing_created_at) AS days_listed,
            (prices->-1->>'price')::NUMERIC AS last_price
          FROM car_offers co
          WHERE computed_generation IS NOT NULL
            AND listing_created_at IS NOT NULL
            AND co.damaged IS NOT TRUE
            AND EXISTS (
              SELECT 1 FROM car_generations cg
              WHERE cg.is_active
                AND LOWER(cg.make) = LOWER(co.make)
                AND LOWER(cg.model) = LOWER(co.model)
                AND cg.generation_name = co.computed_generation
            )
        ) t
        GROUP BY make, model, computed_generation
        HAVING COUNT(*) FILTER (WHERE is_active) > 0
            OR COUNT(*) FILTER (WHERE sold_valid) > 0
        """, nativeQuery = true)
    List<DashboardOverviewProjection> findDashboardOverview(@Param("staleAfterDays") int staleAfterDays);

    /**
     * Same grain and {@code sold_valid} derivation as {@link #findDashboardOverview}, but for the
     * monthly campaign's "fastest mover" story: window is parameterized (trailing N days, not a
     * fixed 90), a {@code minSoldCount} floor drops any generation whose sample is too thin to
     * name in a marketing email, and sold rows are split into "sold near the price median" vs
     * "sold above it" (band width {@code nearMedianBandPct}) to back the pricing tip — a bucket
     * under 2 samples reports {@code NULL} rather than a noisy average, so the template can omit
     * the tip instead of asserting a data-thin split.
     */
    @Query(value = """
        WITH base AS (
          SELECT
            make,
            model,
            computed_generation,
            (NOT COALESCE(is_for_sale, true)
              AND delisted_at >= CURRENT_DATE - make_interval(days => :windowDays)
              AND (delisted_at - listing_created_at) >= 2) AS sold_valid,
            (delisted_at - listing_created_at) AS days_to_sell,
            (prices->-1->>'price')::NUMERIC AS last_price
          FROM car_offers co
          WHERE computed_generation IS NOT NULL
            AND listing_created_at IS NOT NULL
            AND co.damaged IS NOT TRUE
            AND EXISTS (
              SELECT 1 FROM car_generations cg
              WHERE cg.is_active
                AND LOWER(cg.make) = LOWER(co.make)
                AND LOWER(cg.model) = LOWER(co.model)
                AND cg.generation_name = co.computed_generation
            )
        ),
        medians AS (
          SELECT
            make,
            model,
            computed_generation,
            COUNT(*) FILTER (WHERE sold_valid) AS sold_count,
            PERCENTILE_CONT(0.5) WITHIN GROUP (ORDER BY days_to_sell) FILTER (WHERE sold_valid) AS median_days_to_sell,
            PERCENTILE_CONT(0.5) WITHIN GROUP (ORDER BY last_price) FILTER (WHERE sold_valid) AS price_median
          FROM base
          GROUP BY make, model, computed_generation
          HAVING COUNT(*) FILTER (WHERE sold_valid) >= :minSoldCount
        ),
        buckets AS (
          SELECT
            b.make,
            b.model,
            b.computed_generation,
            CASE WHEN COUNT(*) FILTER (WHERE b.sold_valid AND b.last_price <= m.price_median * (1 + :nearMedianBandPct)) >= 5
              THEN PERCENTILE_CONT(0.5) WITHIN GROUP (ORDER BY b.days_to_sell) FILTER (WHERE b.sold_valid AND b.last_price <= m.price_median * (1 + :nearMedianBandPct))
            END AS near_median_days,
            CASE WHEN COUNT(*) FILTER (WHERE b.sold_valid AND b.last_price > m.price_median * (1 + :nearMedianBandPct)) >= 5
              THEN PERCENTILE_CONT(0.5) WITHIN GROUP (ORDER BY b.days_to_sell) FILTER (WHERE b.sold_valid AND b.last_price > m.price_median * (1 + :nearMedianBandPct))
            END AS above_median_days
          FROM base b
          JOIN medians m
            ON m.make = b.make AND m.model = b.model AND m.computed_generation = b.computed_generation
          GROUP BY b.make, b.model, b.computed_generation
        )
        SELECT
          m.make,
          m.model,
          m.computed_generation AS computedGeneration,
          m.sold_count AS soldCount,
          ROUND(m.median_days_to_sell) AS medianDaysToSell,
          m.price_median AS priceMedian,
          ROUND(bk.near_median_days) AS nearMedianDays,
          ROUND(bk.above_median_days) AS aboveMedianDays
        FROM medians m
        JOIN buckets bk
          ON bk.make = m.make AND bk.model = m.model AND bk.computed_generation = m.computed_generation
        ORDER BY m.median_days_to_sell ASC
        LIMIT 1
        """, nativeQuery = true)
    List<FastestMoverProjection> findFastestMover(
            @Param("windowDays") int windowDays,
            @Param("minSoldCount") int minSoldCount,
            @Param("nearMedianBandPct") double nearMedianBandPct);

    /**
     * The monthly campaign's "long-stayer" story: active listings (never sold-side) grouped by
     * generation, counting how many have sat for at least {@code staleDaysThreshold} days
     * ({@code staleCount}, gated by {@code minStaleCount} so a single old listing doesn't get
     * called out by name) out of how many are live ({@code activeCount}, gated by
     * {@code minActiveCount}). Ranked by the stale <b>share</b>, not the stale count: by count the
     * model with the most listings wins nearly every month, which says "popular", not "stuck" and how their average price compares to the generation's overall active
     * price median ({@code priceGapPct} — positive means the stale ones are priced above the rest
     * of current inventory). No sold-side window applies; "active" is current by definition, same
     * as the rest of this class's active-side queries.
     */
    @Query(value = """
        WITH active AS (
          SELECT
            make,
            model,
            computed_generation,
            (CURRENT_DATE - listing_created_at) AS days_listed,
            (prices->-1->>'price')::NUMERIC AS last_price
          FROM car_offers co
          WHERE is_for_sale = true
            AND computed_generation IS NOT NULL
            AND listing_created_at IS NOT NULL
            AND co.damaged IS NOT TRUE
            AND EXISTS (
              SELECT 1 FROM car_generations cg
              WHERE cg.is_active
                AND LOWER(cg.make) = LOWER(co.make)
                AND LOWER(cg.model) = LOWER(co.model)
                AND cg.generation_name = co.computed_generation
            )
        ),
        gen_stats AS (
          SELECT
            make,
            model,
            computed_generation,
            COUNT(*) FILTER (WHERE days_listed >= :staleDaysThreshold) AS stale_count,
            COUNT(*) AS active_count,
            PERCENTILE_CONT(0.5) WITHIN GROUP (ORDER BY last_price) AS active_price_median,
            AVG(last_price) FILTER (WHERE days_listed >= :staleDaysThreshold) AS stale_avg_price
          FROM active
          GROUP BY make, model, computed_generation
          HAVING COUNT(*) FILTER (WHERE days_listed >= :staleDaysThreshold) >= :minStaleCount
             AND COUNT(*) >= :minActiveCount
        )
        SELECT
          make,
          model,
          computed_generation AS computedGeneration,
          stale_count AS staleCount,
          active_count AS activeCount,
          ROUND((stale_avg_price - active_price_median) / NULLIF(active_price_median, 0) * 100) AS priceGapPct
        FROM gen_stats
        ORDER BY stale_count::NUMERIC / active_count DESC, stale_count DESC
        LIMIT 1
        """, nativeQuery = true)
    List<LongStayerProjection> findLongestStayer(
            @Param("staleDaysThreshold") int staleDaysThreshold,
            @Param("minStaleCount") int minStaleCount,
            @Param("minActiveCount") int minActiveCount);

    /**
     * Sold offers for the detail page. Same 90-day delist window and ≥2-day lifetime
     * guard as the dashboard, so both surfaces describe the same population.
     */
    @Query(value = """
        SELECT
            co.engine,
            co.gearbox,
            co.km,
            (co.prices->-1->>'price')::NUMERIC AS lastPrice,
            co.listing_created_at AS listingCreatedAt,
            co.delisted_at AS soldDate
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
          AND (CAST(:#{#filter.gearbox} AS TEXT) IS NULL OR co.gearbox = :#{#filter.gearbox})
          AND (CAST(:#{#filter.allWheelDrive} AS BOOLEAN) IS NULL OR co.all_wheel_drive = :#{#filter.allWheelDrive})
          AND co.is_for_sale = false
          AND co.listing_created_at IS NOT NULL
          AND co.damaged IS NOT TRUE
          AND co.delisted_at >= CURRENT_DATE - INTERVAL '90 days'
          AND (co.delisted_at - co.listing_created_at) >= 2
        """, nativeQuery = true)
    List<SoldCarRawProjection> findSoldOffers(@Param("filter") CarOfferFilterQuery filter);

    /**
     * Active offers matching the same filter — price context (asking prices), active counts,
     * and how long each has been live. Active = current by definition, so no time window;
     * see class javadoc for why there is no updated_at staleness filter.
     *
     * <p>{@code daysListed} is how long the listing has been live <em>so far</em> and is
     * deliberately not days-to-sell: these cars have not sold, so they can never feed the
     * sold-side distribution. It exists because the live age distribution is the only
     * well-calibrated basis for "this car has sat too long" — measuring an unsold car
     * against sold days-to-sell is survivorship-biased and flags ~44% of all inventory
     * (see {@code MarketAgingResolver}). Free to select: the {@code listing_created_at IS
     * NOT NULL} filter below was already there, so this adds a column, not rows.
     */
    @Query(value = """
        SELECT
            co.engine,
            co.gearbox,
            co.km,
            (co.prices->-1->>'price')::NUMERIC AS lastPrice,
            (CURRENT_DATE - co.listing_created_at) AS daysListed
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
          AND (CAST(:#{#filter.gearbox} AS TEXT) IS NULL OR co.gearbox = :#{#filter.gearbox})
          AND (CAST(:#{#filter.allWheelDrive} AS BOOLEAN) IS NULL OR co.all_wheel_drive = :#{#filter.allWheelDrive})
          AND co.is_for_sale = true
          AND co.listing_created_at IS NOT NULL
          AND co.damaged IS NOT TRUE
        """, nativeQuery = true)
    List<ActiveCarRawProjection> findActiveOffers(@Param("filter") CarOfferFilterQuery filter);

    /** Dedupe lookup for dealer storefront imports: which of these marketplace ids already exist. */
    List<CarOfferEntity> findByPlatformIdIn(Collection<String> platformIds);

    /**
     * Attributes offers seen on a dealer's storefront scan to that storefront. Overwrite
     * (not COALESCE) is intentional — appearing on this storefront now beats any older
     * value — and {@code IS DISTINCT FROM} skips dead writes. Native rather than an entity
     * save for the same reason as {@link #extractListingFlagsBatch}: a JPA save would
     * bump {@code updated_at} via {@code @UpdateTimestamp} on rows whose data didn't change.
     */
    @Modifying
    @Query(value = """
        UPDATE car_offers
        SET dealer_url = :dealerUrl
        WHERE platform_id IN (:platformIds)
          AND dealer_url IS DISTINCT FROM :dealerUrl
        """, nativeQuery = true)
    int stampDealerUrl(@Param("dealerUrl") String dealerUrl,
                       @Param("platformIds") Collection<String> platformIds);

    /**
     * How much of the scraped market carries a dealer identity at all. {@code dealer_url} is
     * only parsed for marketplace dealers with a storefront, and only on detail pages fetched
     * since V30, so this coverage ratio is the precondition for anything built on per-dealer
     * data (auto-matching a registered dealer to their storefront, competitor views, outbound).
     *
     * <p>{@code registeredDealers} counts storefronts already claimed by a user account, counted
     * from the {@code users} side (a handful of rows) rather than by filtering the offer scan.
     * Either way it must not be a join: {@code users.storefront_url} is deliberately not unique,
     * so joining would double-count offers whenever two accounts claim one storefront.
     */
    @Query(value = """
        SELECT
          COUNT(*) AS totalOffers,
          COUNT(*) FILTER (WHERE is_for_sale) AS activeOffers,
          COUNT(*) FILTER (WHERE dealer_url IS NOT NULL) AS offersWithDealer,
          COUNT(*) FILTER (WHERE is_for_sale AND dealer_url IS NOT NULL) AS activeOffersWithDealer,
          COUNT(DISTINCT dealer_url) AS distinctDealers,
          (
            SELECT COUNT(DISTINCT u.storefront_url)
            FROM users u
            WHERE u.storefront_url IS NOT NULL
              AND EXISTS (SELECT 1 FROM car_offers c WHERE c.dealer_url = u.storefront_url)
          ) AS registeredDealers
        FROM car_offers
        """, nativeQuery = true)
    DealerMarketCoverageProjection findDealerMarketCoverage();

    /**
     * One row per storefront we can see, largest live inventory first — the addressable dealer
     * market and, filtered to {@code registered = false}, the ranked outbound list.
     *
     * <p>{@code soldLast90d} uses the same sold-side rules as every other query here (90-day
     * window on delist date, ≥2-day lifetime guard), so a dealer's turnover is comparable with
     * the model-level numbers. {@code dealerName}/{@code dealerLocation} take MAX over the
     * group because the scraper re-parses them per listing and they can differ in whitespace.
     */
    @Query(value = """
        SELECT
          d.dealer_url AS dealerUrl,
          d.dealer_name AS dealerName,
          d.dealer_location AS dealerLocation,
          d.active_offers AS activeOffers,
          d.sold_last_90d AS soldLast90d,
          EXISTS (SELECT 1 FROM users u WHERE u.storefront_url = d.dealer_url) AS registered
        FROM (
          SELECT
            dealer_url,
            MAX(dealer_name) AS dealer_name,
            MAX(dealer_location) AS dealer_location,
            COUNT(*) FILTER (WHERE is_for_sale) AS active_offers,
            COUNT(*) FILTER (
              WHERE NOT COALESCE(is_for_sale, true)
                AND listing_created_at IS NOT NULL
                AND delisted_at >= CURRENT_DATE - INTERVAL '90 days'
                AND (delisted_at - listing_created_at) >= 2
            ) AS sold_last_90d
          FROM car_offers
          WHERE dealer_url IS NOT NULL
          GROUP BY dealer_url
        ) d
        ORDER BY d.active_offers DESC, d.sold_last_90d DESC
        LIMIT :limit
        """, nativeQuery = true)
    List<DealerMarketRowProjection> findDealerMarketRows(@Param("limit") int limit);

    /**
     * Measures how many "sold" rows are really delete-and-repost churn: a sold listing is
     * suspect when a near-identical listing appears within {@code maxGapDays} of its delist
     * date. This is the number the ≥2-day lifetime guard is standing in for — the guard only
     * catches same-day bumps, so everything slower than that is currently counted as a sale.
     *
     * <p>Two strengths of evidence are reported, and {@code dealerMatched} is deliberately a
     * strict refinement of {@code specMatched} (same conditions plus the same {@code dealer_url})
     * so the two genuinely bracket the answer rather than merely overlapping. {@code specMatched}
     * over-counts: spec+price similarity also matches a different but comparable car.
     * {@code dealerMatched} under-counts: it is only observable where dealer identity was parsed
     * at all (see {@link #findDealerMarketCoverage}). The real rate lies between the two — never
     * sum them, and never quote one without the other.
     *
     * <p>Diagnostic, not a hot path: it is a self-join over the sold window with no supporting
     * index, so run it off-peak rather than on a request users are waiting on.
     */
    @Query(value = """
        WITH sold AS (
          SELECT
            id, make, model, computed_generation, computed_year, ps, km, dealer_url, delisted_at,
            (prices->-1->>'price')::NUMERIC AS last_price
          FROM car_offers
          WHERE NOT COALESCE(is_for_sale, true)
            AND listing_created_at IS NOT NULL
            AND delisted_at >= CURRENT_DATE - make_interval(days => :windowDays)
            AND (delisted_at - listing_created_at) >= 2
        ),
        successor AS (
          SELECT
            s.id,
            EXISTS (
              SELECT 1 FROM car_offers n
              WHERE n.id <> s.id
                AND n.listing_created_at IS NOT NULL
                AND n.listing_created_at >= s.delisted_at
                AND n.listing_created_at <= s.delisted_at + CAST(:maxGapDays AS INTEGER)
                AND LOWER(n.make) = LOWER(s.make)
                AND LOWER(n.model) = LOWER(s.model)
                AND n.computed_generation IS NOT DISTINCT FROM s.computed_generation
                AND n.computed_year IS NOT DISTINCT FROM s.computed_year
                AND ABS(COALESCE(n.km, 0) - COALESCE(s.km, 0)) <= CAST(:kmTolerance AS INTEGER)
                AND (n.prices->-1->>'price')::NUMERIC BETWEEN
                        s.last_price * (1 - CAST(:pricePct AS NUMERIC))
                    AND s.last_price * (1 + CAST(:pricePct AS NUMERIC))
            ) AS spec_match,
            EXISTS (
              SELECT 1 FROM car_offers n
              WHERE n.id <> s.id
                AND s.dealer_url IS NOT NULL
                AND n.dealer_url = s.dealer_url
                AND n.listing_created_at IS NOT NULL
                AND n.listing_created_at >= s.delisted_at
                AND n.listing_created_at <= s.delisted_at + CAST(:maxGapDays AS INTEGER)
                AND LOWER(n.make) = LOWER(s.make)
                AND LOWER(n.model) = LOWER(s.model)
                AND n.computed_generation IS NOT DISTINCT FROM s.computed_generation
                AND n.computed_year IS NOT DISTINCT FROM s.computed_year
                AND ABS(COALESCE(n.km, 0) - COALESCE(s.km, 0)) <= CAST(:kmTolerance AS INTEGER)
                AND (n.prices->-1->>'price')::NUMERIC BETWEEN
                        s.last_price * (1 - CAST(:pricePct AS NUMERIC))
                    AND s.last_price * (1 + CAST(:pricePct AS NUMERIC))
            ) AS dealer_match
          FROM sold s
        )
        SELECT
          COUNT(*) AS soldRows,
          COUNT(*) FILTER (WHERE spec_match) AS specMatched,
          COUNT(*) FILTER (WHERE dealer_match) AS dealerMatched
        FROM successor
        """, nativeQuery = true)
    RepostRateProjection measureRepostRate(@Param("windowDays") int windowDays,
                                           @Param("maxGapDays") int maxGapDays,
                                           @Param("kmTolerance") int kmTolerance,
                                           @Param("pricePct") double pricePct);
}
