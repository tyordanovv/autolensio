package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.teamstats.TeamStatsPersistenceAdapter;
import com.autolendio.autolendio_analytics.application.dto.admin.TeamStats;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The team chat's stats are one native query over a dozen tables, so only a real Postgres proves the column names,
 * the parameter types (timestamptz, a zone-less timestamp, dates) and the admin exclusion.
 */
@Testcontainers
@DataJpaTest
class TeamStatsPersistenceIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("testdb")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void overrideProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    private static final ZoneId SOFIA = ZoneId.of("Europe/Sofia");
    /** Monday 14 to Monday 21 December, Sofia time. */
    private static final Instant FROM = Instant.parse("2026-12-13T22:00:00Z");
    private static final Instant TO = Instant.parse("2026-12-20T22:00:00Z");

    @Autowired private DataSource dataSource;
    private NamedParameterJdbcTemplate jdbc;
    private TeamStatsPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        jdbc = new NamedParameterJdbcTemplate(dataSource);
        adapter = new TeamStatsPersistenceAdapter(jdbc);
    }

    @Test
    void anEmptyDatabaseCountsZeroEverywhere() {
        TeamStats stats = adapter.count(FROM, TO, SOFIA, List.of());

        assertEquals(new TeamStats(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0), stats);
    }

    @Test
    void countsTheWeekAndLeavesAdminsOut() {
        user("dealer-new", "new@example.com", "DEALER", "2026-12-15T10:00:00Z", "2026-12-21T08:00:00Z", true);
        user("dealer-old", "old@example.com", "DEALER", "2026-11-01T10:00:00Z", "2026-12-16T08:00:00Z", true);
        user("carrier-new", "carrier@example.com", "CARRIER", "2026-12-20T21:30:00Z", null, false);
        user("too-late", "late@example.com", "DEALER", "2026-12-20T22:00:00Z", null, false);
        user("admin", "Admin@Autolensio.com", "DEALER", "2026-12-15T10:00:00Z", "2026-12-20T10:00:00Z", true);

        // Contact dates are Sofia days: the 14th counts, the 21st (next week) does not.
        crmNote("dealer-new", "admin", LocalDate.parse("2026-12-14"));
        crmNote("dealer-old", "admin", LocalDate.parse("2026-12-21"));
        crmNote("dealer-old", "admin", null);

        usage("dealer-new", "2026-12-15T10:00:00");
        usage("dealer-new", "2026-12-16T10:00:00");
        usage("admin", "2026-12-16T10:00:00");

        long trip = trip("carrier-new", "2026-12-16T10:00:00Z");
        jdbc.update("INSERT INTO transport_contact_reveals (trip_id, dealer_id, revealed_at) VALUES (:trip, 'dealer-new', :at)",
                new MapSqlParameterSource("trip", trip).addValue("at", at("2026-12-17T10:00:00Z")));

        TeamStats stats = adapter.count(FROM, TO, SOFIA, List.of("admin@autolensio.com"));

        assertEquals(1, stats.dealersRegistered(), "the admin and the one at Monday 00:00 are out");
        assertEquals(1, stats.carriersRegistered(), "23:30 on Sunday in Sofia is still the week");
        assertEquals(1, stats.registeredVerified());
        assertEquals(2, stats.dealersActive(), "seen since Monday, including this morning");
        assertEquals(0, stats.carriersActive());
        assertEquals(1, stats.contacted());
        assertEquals(2, stats.analyticsQueries());
        assertEquals(1, stats.analyticsUsers());
        assertEquals(1, stats.tripsPosted());
        assertEquals(1, stats.dealerRevealsOfCarriers());
        assertEquals(0, stats.loadsPosted());
    }

    private void user(String id, String email, String type, String createdAt, String lastSeenAt, boolean verified) {
        jdbc.update("""
                INSERT INTO users (id, email, first_name, last_name, unsubscribe_token, account_type, email_verified,
                                   created_at, last_seen_at)
                VALUES (:id, :email, 'Test', 'User', :token, :type, :verified, :created, :seen)""",
                new MapSqlParameterSource("id", id).addValue("email", email)
                        .addValue("token", UUID.randomUUID().toString().replace("-", ""))
                        .addValue("type", type).addValue("verified", verified)
                        .addValue("created", at(createdAt))
                        .addValue("seen", lastSeenAt == null ? null : at(lastSeenAt)));
    }

    private void crmNote(String userId, String authorId, LocalDate contactedOn) {
        jdbc.update("""
                INSERT INTO user_crm_notes (user_id, author_user_id, note, contacted_on)
                VALUES (:user, :author, 'бележка', :day)""",
                new MapSqlParameterSource("user", userId).addValue("author", authorId).addValue("day", contactedOn));
    }

    /** queried_at is a TIMESTAMP without a zone, in UTC. */
    private void usage(String userId, String queriedAtUtc) {
        jdbc.update("""
                INSERT INTO user_analytics_usage (user_id, make, model, generation, usage_month, queried_at, query_fingerprint)
                VALUES (:user, 'Honda', 'Civic', 'X', '2026-12', CAST(:at AS timestamp), 'fp')""",
                new MapSqlParameterSource("user", userId).addValue("at", queriedAtUtc));
    }

    private long trip(String carrierId, String createdAt) {
        return jdbc.queryForObject("""
                INSERT INTO transport_trips (carrier_id, departure_date, free_spots, capacity, created_at)
                VALUES (:carrier, DATE '2026-12-28', 3, 8, :at) RETURNING id""",
                new MapSqlParameterSource("carrier", carrierId).addValue("at", at(createdAt)), Long.class);
    }

    private static OffsetDateTime at(String instant) {
        return OffsetDateTime.ofInstant(Instant.parse(instant), ZoneOffset.UTC);
    }
}
