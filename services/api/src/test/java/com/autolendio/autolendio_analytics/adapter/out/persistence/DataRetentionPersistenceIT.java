package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.retention.DataRetentionPersistenceAdapter;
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
import java.sql.Types;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The retention deletes are plain SQL over a dozen tables, so only a real Postgres proves the
 * column names, the cascades and that an account something still refers to is skipped rather
 * than failed on. Each test runs in one transaction, so {@code now()} is the same instant in the
 * fixtures and in the deletes.
 */
@Testcontainers
@DataJpaTest
class DataRetentionPersistenceIT {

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

    @Autowired private DataSource dataSource;
    private NamedParameterJdbcTemplate jdbc;
    private DataRetentionPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        jdbc = new NamedParameterJdbcTemplate(dataSource);
        adapter = new DataRetentionPersistenceAdapter(jdbc);
    }

    // ── one-time tokens ──────────────────────────────────────────────────────

    @Test
    void deletesOneTimeTokensAWeekAfterTheyExpire() {
        user("u1", true, 400);
        token("password_reset_tokens", "reset-old", "u1", -8);
        token("password_reset_tokens", "reset-recent", "u1", -6);
        token("email_verification_tokens", "verify-old", "u1", -8);
        token("email_verification_tokens", "verify-live", "u1", 1);

        assertEquals(2, adapter.deleteExpiredOneTimeTokens(7));

        assertEquals(List.of("reset-recent"), ids("password_reset_tokens"));
        assertEquals(List.of("verify-live"), ids("email_verification_tokens"));
    }

    // ── unverified accounts ──────────────────────────────────────────────────

    @Test
    void deletesAnUnverifiedAccountAfterAMonthWithEverythingKeptForIt() {
        user("gone", false, 31);
        token("email_verification_tokens", "verify", "gone", -30);
        token("password_reset_tokens", "reset", "gone", -30);
        usage("gone", 1);
        update("""
                INSERT INTO user_subscription_plans (user_id, plan_type, model_limit_per_month, query_limit_per_month, created_at, updated_at)
                VALUES ('gone', 'FREE', 3, 10, now(), now())""");
        update("INSERT INTO user_usage_limits (user_id, usage_month, last_updated) VALUES ('gone', '2026-11', now())");
        update("""
                INSERT INTO analytics_configurations (user_id, configuration_name, make, model, generation, created_at, updated_at)
                VALUES ('gone', 'Сивик', 'Honda', 'Civic', 'X', now(), now())""");
        update("INSERT INTO dealer_cars (user_id, make, model, year, km, ps, price) VALUES ('gone', 'Honda', 'Civic', 2018, 100000, 150, 15000)");
        update("INSERT INTO user_onboarding_progress (user_id, tour_key, completed_at) VALUES ('gone', 'dashboard', now())");
        update("""
                INSERT INTO lifecycle_emails (id, user_id, email_type, dedupe_key, category, tracking_token, sent_at)
                VALUES ('le-1', 'gone', 'VERIFICATION_REMINDER', '1', 'ACCOUNT', 'tracking-1', now())""");

        assertEquals(1, adapter.deleteUnverifiedAccounts(30));

        for (String table : List.of("users", "email_verification_tokens", "password_reset_tokens", "user_analytics_usage",
                "user_subscription_plans", "user_usage_limits", "analytics_configurations", "dealer_cars",
                "user_onboarding_progress", "lifecycle_emails")) {
            assertEquals(0, count(table), table);
        }
    }

    @Test
    void keepsAccountsThatAreVerifiedRecentOrOfUnknownAge() {
        user("verified", true, 400);
        user("recent", false, 29);
        user("unknown-age", false, 400);
        update("UPDATE users SET created_at = NULL WHERE id = 'unknown-age'");

        assertEquals(0, adapter.deleteUnverifiedAccounts(30));

        assertEquals(List.of("recent", "unknown-age", "verified"), ids("users"));
    }

    @Test
    void keepsAnUnverifiedAccountThatSomethingStillRefersTo() {
        user("admin", true, 400);
        user("noted", false, 60);
        update("INSERT INTO user_crm_notes (user_id, author_user_id, note) VALUES ('noted', 'admin', 'обадих се')");
        user("carrier", false, 60);
        trip("carrier", 10);
        user("dealer", false, 60);
        load("dealer", 10);
        user("plain", false, 60);
        usage("plain", 1);

        assertEquals(1, adapter.deleteUnverifiedAccounts(30));

        assertEquals(List.of("admin", "carrier", "dealer", "noted"), ids("users"));
        assertEquals(0, count("user_analytics_usage"));
    }

    // ── query log, leads, transport ──────────────────────────────────────────

    @Test
    void deletesAnalyticsQueriesOlderThanTwoYears() {
        user("u1", true, 1000);
        usage("u1", 25);
        usage("u1", 23);

        assertEquals(1, adapter.deleteAnalyticsUsage(24));

        assertEquals(1, count("user_analytics_usage"));
    }

    @Test
    void deletesConsumerLeadsNotRequestedForAYear() {
        lead("old@example.com", 13);
        lead("recent@example.com", 11);

        assertEquals(1, adapter.deleteConsumerLeads(12));

        assertEquals(List.of("recent@example.com"),
                jdbc.queryForList("SELECT email FROM consumer_leads", Map.of(), String.class));
    }

    @Test
    void deletesTripsAndLoadsTwoYearsAfterTheirDatesWithTheirStopsCarsAndReveals() {
        user("carrier", true, 1000);
        user("dealer", true, 1000);
        long oldTrip = trip("carrier", 25 * 31);
        long recentTrip = trip("carrier", 23 * 30);
        update("INSERT INTO transport_trip_stops (trip_id, position, country_code, city) VALUES (" + oldTrip + ", 0, 'BG', 'София')");
        update("INSERT INTO transport_contact_reveals (trip_id, dealer_id) VALUES (" + oldTrip + ", 'dealer')");
        long oldLoad = load("dealer", 25 * 31);
        long recentLoad = load("dealer", 23 * 30);
        update("INSERT INTO transport_load_cars (load_id, position, description) VALUES (" + oldLoad + ", 0, 'Golf 7')");
        update("INSERT INTO transport_load_contact_reveals (load_id, carrier_id) VALUES (" + oldLoad + ", 'carrier')");

        assertEquals(2, adapter.deleteTransportHistory(24));

        assertEquals(List.of(recentTrip), jdbc.queryForList("SELECT id FROM transport_trips", Map.of(), Long.class));
        assertEquals(List.of(recentLoad), jdbc.queryForList("SELECT id FROM transport_loads", Map.of(), Long.class));
        for (String table : List.of("transport_trip_stops", "transport_contact_reveals", "transport_load_cars",
                "transport_load_contact_reveals")) {
            assertEquals(0, count(table), table);
        }
    }

    @Test
    void clearsTheDealerFromListingsDelistedTwoYearsAgoAndKeepsTheListings() {
        offer("old", 25 * 31);
        offer("recent", 23 * 30);
        offer("on-sale", null);

        assertEquals(1, adapter.clearDealerIdentity(24));

        assertEquals(List.of("old"), jdbc.queryForList("""
                SELECT platform_id FROM car_offers
                WHERE dealer_url IS NULL AND dealer_name IS NULL AND dealer_location IS NULL""", Map.of(), String.class));
        assertEquals(3, count("car_offers"));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM car_offers WHERE updated_at <> TIMESTAMP '2025-01-01 00:00'",
                Map.of(), Long.class), "updated_at stays as it was");
    }

    // ── fixtures ─────────────────────────────────────────────────────────────

    /** {@code delistedDaysAgo} null is a listing still on sale. */
    private void offer(String platformId, Integer delistedDaysAgo) {
        jdbc.update("""
                INSERT INTO car_offers (platform_id, make, model, is_for_sale, delisted_at,
                                        dealer_url, dealer_name, dealer_location, updated_at)
                VALUES (:id, 'BMW', '320d', :onSale, CURRENT_DATE - CAST(:days AS INTEGER),
                        'https://dealer.mobile.bg', 'Дилър', 'гр. София', TIMESTAMP '2025-01-01 00:00')""",
                new MapSqlParameterSource("id", platformId).addValue("onSale", delistedDaysAgo == null)
                        .addValue("days", delistedDaysAgo, Types.INTEGER));
    }

    private void user(String id, boolean verified, int createdDaysAgo) {
        jdbc.update("""
                INSERT INTO users (id, email, first_name, last_name, unsubscribe_token, email_verified, created_at)
                VALUES (:id, :email, 'Test', 'User', :token, :verified, now() - make_interval(days => :days))""",
                new MapSqlParameterSource("id", id).addValue("email", id + "@example.com")
                        .addValue("token", UUID.randomUUID().toString().replace("-", ""))
                        .addValue("verified", verified).addValue("days", createdDaysAgo));
    }

    /** {@code expiresInDays} below zero is a token that expired that many days ago. */
    private void token(String table, String id, String userId, int expiresInDays) {
        jdbc.update("INSERT INTO " + table + " (id, user_id, token, expires_at) VALUES (:id, :user, :token, now() + make_interval(days => :days))",
                new MapSqlParameterSource("id", id).addValue("user", userId)
                        .addValue("token", UUID.randomUUID().toString()).addValue("days", expiresInDays));
    }

    /** queried_at is a TIMESTAMP without a zone, in UTC. */
    private void usage(String userId, int monthsAgo) {
        jdbc.update("""
                INSERT INTO user_analytics_usage (user_id, make, model, generation, usage_month, queried_at, query_fingerprint)
                VALUES (:user, 'Honda', 'Civic', 'X', '2026-12', (now() AT TIME ZONE 'UTC') - make_interval(months => :months), 'fp')""",
                new MapSqlParameterSource("user", userId).addValue("months", monthsAgo));
    }

    private void lead(String email, int lastRequestedMonthsAgo) {
        jdbc.update("""
                INSERT INTO consumer_leads (email, intent, make, model, generation, year, last_requested_at)
                VALUES (:email, 'SELL', 'Honda', 'Civic', 'X', 2018, now() - make_interval(months => :months))""",
                new MapSqlParameterSource("email", email).addValue("months", lastRequestedMonthsAgo));
    }

    private long trip(String carrierId, int departedDaysAgo) {
        return jdbc.queryForObject("""
                INSERT INTO transport_trips (carrier_id, departure_date, free_spots, capacity)
                VALUES (:carrier, CURRENT_DATE - :days, 3, 8) RETURNING id""",
                new MapSqlParameterSource("carrier", carrierId).addValue("days", departedDaysAgo), Long.class);
    }

    private long load(String dealerId, int pickupEndedDaysAgo) {
        return jdbc.queryForObject("""
                INSERT INTO transport_loads (dealer_id, from_country, from_city, to_country, to_city, pickup_from, pickup_to)
                VALUES (:dealer, 'DE', 'München', 'BG', 'София', CURRENT_DATE - :days - 3, CURRENT_DATE - :days) RETURNING id""",
                new MapSqlParameterSource("dealer", dealerId).addValue("days", pickupEndedDaysAgo), Long.class);
    }

    private void update(String sql) {
        jdbc.update(sql, Map.of());
    }

    private long count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Map.of(), Long.class);
    }

    private List<String> ids(String table) {
        return jdbc.queryForList("SELECT id FROM " + table + " ORDER BY id", Map.of(), String.class);
    }
}
