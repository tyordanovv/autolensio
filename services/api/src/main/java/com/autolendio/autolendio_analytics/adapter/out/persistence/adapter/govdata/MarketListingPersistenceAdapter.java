package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.ListingObservation;
import com.autolendio.autolendio_analytics.application.dto.govdata.ScrapeScope;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.MarketListingQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The listing side of market signals, over plain JDBC: a run streams every listing of every catalog model
 * (~100k rows) into a survival estimate, which is row-stream work rather than a projection query, so it sits with
 * the other govdata JDBC instead of in {@code CarOfferAnalyticsRepository}. The sold-side rules are the same:
 * delist date, at least two days listed, no {@code updated_at}.
 */
@Component
@RequiredArgsConstructor
public class MarketListingPersistenceAdapter implements MarketListingQueryPort {

    private static final Pattern FLOOR = Pattern.compile("/ot-(\\d{4})(?:/|$)");

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public List<ListingObservation> listingObservations(LocalDate asOf) {
        List<ListingObservation> out = new ArrayList<>();
        jdbc.query("""
                WITH canon AS (
                    SELECT DISTINCT ON (lower(make), lower(model)) make, model, lower(make) AS mk, lower(model) AS mdl
                    FROM car_generations
                    WHERE is_active
                    ORDER BY lower(make), lower(model), make, model
                ),
                base AS (
                    SELECT c.make, c.model, co.listing_created_at AS listed, co.delisted_at AS delisted,
                           COALESCE(co.is_for_sale, false) AS for_sale, co.created_at::date AS first_seen
                    FROM car_offers co
                    JOIN canon c ON lower(co.make) = c.mk AND lower(co.model) = c.mdl
                    WHERE co.listing_created_at IS NOT NULL
                      AND co.damaged IS NOT TRUE
                      AND (co.km IS NULL OR co.km < 1000000)
                      AND (co.computed_year IS NULL OR co.computed_year >= 1990)
                      AND COALESCE(NULLIF(co.prices->-1->>'price', '')::numeric, 1000) BETWEEN 500 AND 300000
                ),
                coverage AS (
                    SELECT make, model, MIN(first_seen) AS coverage_start FROM base GROUP BY make, model
                ),
                state AS (
                    SELECT b.make, b.model, b.listed, b.delisted, cv.coverage_start,
                           (NOT b.for_sale AND b.delisted IS NOT NULL AND b.delisted <= CAST(:asOf AS date)) AS closed
                    FROM base b
                    JOIN coverage cv ON cv.make = b.make AND cv.model = b.model
                    WHERE b.listed < CAST(:asOf AS date)
                      -- closed without a delist date: when it ended is unknown, so it cannot be placed in time
                      AND NOT (NOT b.for_sale AND b.delisted IS NULL)
                )
                SELECT make, model, coverage_start,
                       CASE WHEN closed THEN delisted - listed ELSE CAST(:asOf AS date) - listed END AS duration_days,
                       closed AS sold,
                       closed AND delisted >= CAST(:asOf AS date) - 90 AS sold_in_window,
                       GREATEST(0, coverage_start - listed) AS entry_days
                FROM state
                -- a sub-two-day "sale" is a delete-and-repost bump, not a sale
                WHERE NOT (closed AND delisted - listed < 2)
                ORDER BY make, model
                """, new MapSqlParameterSource("asOf", Date.valueOf(asOf)), rs -> {
            out.add(new ListingObservation(
                    rs.getString("make"),
                    rs.getString("model"),
                    rs.getInt("duration_days"),
                    rs.getBoolean("sold"),
                    rs.getBoolean("sold_in_window"),
                    rs.getInt("entry_days"),
                    rs.getDate("coverage_start").toLocalDate()));
        });
        return out;
    }

    @Override
    public List<ScrapeScope> scrapeScopes() {
        Map<String, ScrapeScope> byModel = new LinkedHashMap<>();
        jdbc.query("""
                SELECT c.make, c.model, e.url
                FROM scrape_endpoints e
                JOIN (SELECT DISTINCT ON (lower(make), lower(model)) make, model
                      FROM car_generations ORDER BY lower(make), lower(model), make, model) c
                  ON lower(c.make) = lower(e.make) AND lower(c.model) = lower(e.model)
                WHERE e.is_active
                """, rs -> {
            String make = rs.getString("make");
            String model = rs.getString("model");
            Integer floor = floorYear(rs.getString("url"));
            String key = make.toLowerCase(Locale.ROOT) + "|" + model.toLowerCase(Locale.ROOT);
            // The widest scope wins: one unfloored endpoint means every year is covered.
            byModel.merge(key, new ScrapeScope(make, model, floor), (a, b) ->
                    a.floorYear() == null || b.floorYear() == null ? new ScrapeScope(make, model, null)
                            : new ScrapeScope(make, model, Math.min(a.floorYear(), b.floorYear())));
        });
        return new ArrayList<>(byModel.values());
    }

    /** "…/audi/a6/ot-2011/namira-se-v-balgariya" → 2011. */
    static Integer floorYear(String url) {
        Matcher m = FLOOR.matcher(url == null ? "" : url);
        return m.find() ? Integer.valueOf(m.group(1)) : null;
    }
}
