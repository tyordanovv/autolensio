package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.teamstats;

import com.autolendio.autolendio_analytics.application.dto.admin.TeamStats;
import com.autolendio.autolendio_analytics.domain.port.out.admin.TeamStatsQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * One round trip of counts across users, CRM, analytics, garage, transport and consumer leads. Plain JDBC because
 * it spans tables no single repository owns, and it is a handful of {@code count(*)}s, not a projection.
 */
@Component
@RequiredArgsConstructor
public class TeamStatsPersistenceAdapter implements TeamStatsQueryPort {

    private static final String SQL = """
            WITH admins AS (SELECT id FROM users WHERE lower(email) IN (:admins))
            SELECT
              (SELECT count(*) FROM users u WHERE u.created_at >= :from AND u.created_at < :to
                  AND u.account_type <> 'CARRIER' AND u.id NOT IN (SELECT id FROM admins)) AS dealers_registered,
              (SELECT count(*) FROM users u WHERE u.created_at >= :from AND u.created_at < :to
                  AND u.account_type = 'CARRIER' AND u.id NOT IN (SELECT id FROM admins)) AS carriers_registered,
              (SELECT count(*) FROM users u WHERE u.created_at >= :from AND u.created_at < :to
                  AND u.email_verified AND u.id NOT IN (SELECT id FROM admins)) AS registered_verified,
              (SELECT count(*) FROM users u WHERE u.last_seen_at >= :from
                  AND u.account_type <> 'CARRIER' AND u.id NOT IN (SELECT id FROM admins)) AS dealers_active,
              (SELECT count(*) FROM users u WHERE u.last_seen_at >= :from
                  AND u.account_type = 'CARRIER' AND u.id NOT IN (SELECT id FROM admins)) AS carriers_active,
              (SELECT count(DISTINCT n.user_id) FROM user_crm_notes n
                  WHERE n.contacted_on >= :fromDay AND n.contacted_on < :toDay) AS contacted,
              (SELECT count(*) FROM user_analytics_usage a WHERE a.queried_at >= :fromUtc AND a.queried_at < :toUtc
                  AND a.user_id NOT IN (SELECT id FROM admins)) AS analytics_queries,
              (SELECT count(DISTINCT a.user_id) FROM user_analytics_usage a
                  WHERE a.queried_at >= :fromUtc AND a.queried_at < :toUtc
                  AND a.user_id NOT IN (SELECT id FROM admins)) AS analytics_users,
              (SELECT count(*) FROM dealer_imported_offers d WHERE d.created_at >= :from AND d.created_at < :to
                  AND d.user_id NOT IN (SELECT id FROM admins))
                + (SELECT count(*) FROM dealer_cars d WHERE d.created_at >= :from AND d.created_at < :to
                  AND d.user_id NOT IN (SELECT id FROM admins)) AS garage_cars_added,
              (SELECT count(*) FROM transport_loads l WHERE l.created_at >= :from AND l.created_at < :to
                  AND l.dealer_id NOT IN (SELECT id FROM admins)) AS loads_posted,
              (SELECT coalesce(sum(c.car_count), 0) FROM transport_load_cars c JOIN transport_loads l ON l.id = c.load_id
                  WHERE l.created_at >= :from AND l.created_at < :to
                  AND l.dealer_id NOT IN (SELECT id FROM admins)) AS load_cars_posted,
              (SELECT count(*) FROM transport_loads l WHERE l.closed_at >= :from AND l.closed_at < :to
                  AND l.dealer_id NOT IN (SELECT id FROM admins)) AS loads_closed,
              (SELECT count(*) FROM transport_trips t WHERE t.created_at >= :from AND t.created_at < :to
                  AND t.carrier_id NOT IN (SELECT id FROM admins)) AS trips_posted,
              (SELECT count(*) FROM transport_load_contact_reveals r WHERE r.revealed_at >= :from AND r.revealed_at < :to
                  AND r.carrier_id NOT IN (SELECT id FROM admins)) AS carrier_reveals,
              (SELECT count(*) FROM transport_contact_reveals r WHERE r.revealed_at >= :from AND r.revealed_at < :to
                  AND r.dealer_id NOT IN (SELECT id FROM admins)) AS dealer_reveals,
              (SELECT count(*) FROM consumer_leads c WHERE c.created_at >= :from AND c.created_at < :to
                  AND c.intent = 'SELL') AS consumer_sell_leads,
              (SELECT count(*) FROM consumer_leads c WHERE c.created_at >= :from AND c.created_at < :to
                  AND c.intent = 'BUY') AS consumer_buy_leads
            """;

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public TeamStats count(Instant from, Instant to, ZoneId zone, Collection<String> excludedEmails) {
        List<String> admins = excludedEmails.stream().map(email -> email.toLowerCase(Locale.ROOT)).toList();
        MapSqlParameterSource params = new MapSqlParameterSource()
                // IN () is a syntax error; no account has an empty email.
                .addValue("admins", admins.isEmpty() ? List.of("") : admins)
                .addValue("from", OffsetDateTime.ofInstant(from, ZoneOffset.UTC))
                .addValue("to", OffsetDateTime.ofInstant(to, ZoneOffset.UTC))
                // user_analytics_usage.queried_at is a TIMESTAMP without a zone, which
                // Hibernate writes in UTC.
                .addValue("fromUtc", LocalDateTime.ofInstant(from, ZoneOffset.UTC))
                .addValue("toUtc", LocalDateTime.ofInstant(to, ZoneOffset.UTC))
                .addValue("fromDay", LocalDate.ofInstant(from, zone))
                // The day the period ends in counts whole: /stats ends now, and today's calls belong in it.
                .addValue("toDay", LocalDate.ofInstant(to.minusNanos(1), zone).plusDays(1));
        return jdbc.queryForObject(SQL, params, (rs, row) -> new TeamStats(
                rs.getLong("dealers_registered"),
                rs.getLong("carriers_registered"),
                rs.getLong("registered_verified"),
                rs.getLong("dealers_active"),
                rs.getLong("carriers_active"),
                rs.getLong("contacted"),
                rs.getLong("analytics_queries"),
                rs.getLong("analytics_users"),
                rs.getLong("garage_cars_added"),
                rs.getLong("loads_posted"),
                rs.getLong("load_cars_posted"),
                rs.getLong("loads_closed"),
                rs.getLong("trips_posted"),
                rs.getLong("carrier_reveals"),
                rs.getLong("dealer_reveals"),
                rs.getLong("consumer_sell_leads"),
                rs.getLong("consumer_buy_leads")));
    }
}
