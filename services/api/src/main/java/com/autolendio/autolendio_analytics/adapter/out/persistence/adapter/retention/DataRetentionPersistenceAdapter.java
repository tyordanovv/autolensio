package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.retention;

import com.autolendio.autolendio_analytics.domain.port.out.system.DataRetentionPort;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Plain SQL deletes: these span tables of several modules and never need an entity. Cutoffs are
 * computed by the database ({@code now()}), so the server's time zone can't shift them.
 */
@Component
@RequiredArgsConstructor
public class DataRetentionPersistenceAdapter implements DataRetentionPort {

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    @Transactional
    public int deleteExpiredOneTimeTokens(int days) {
        MapSqlParameterSource params = new MapSqlParameterSource("days", days);
        return jdbc.update("DELETE FROM password_reset_tokens WHERE expires_at < now() - make_interval(days => :days)", params)
                + jdbc.update("DELETE FROM email_verification_tokens WHERE expires_at < now() - make_interval(days => :days)", params);
    }

    /**
     * One statement, so the accounts chosen and everything deleted with them come from one
     * snapshot. The tables that refer to {@code users} without a foreign key go explicitly; the
     * email log and refresh tokens cascade. An account any table with a plain foreign key still
     * refers to is skipped rather than failed on: a CRM note means the team is talking to that
     * person, and the rest only exist for accounts that did something. A table added later with
     * a foreign key to {@code users} belongs in that list.
     */
    @Override
    @Transactional
    public int deleteUnverifiedAccounts(int days) {
        return jdbc.update("""
                WITH doomed AS (
                    SELECT u.id
                    FROM users u
                    WHERE NOT u.email_verified
                      AND u.created_at < now() - make_interval(days => :days)
                      AND NOT EXISTS (SELECT 1 FROM user_crm_notes n WHERE n.user_id = u.id OR n.author_user_id = u.id)
                      AND NOT EXISTS (SELECT 1 FROM admin_email_recipients r WHERE r.user_id = u.id)
                      AND NOT EXISTS (SELECT 1 FROM admin_emails e WHERE e.sent_by = u.id)
                      AND NOT EXISTS (SELECT 1 FROM dealer_imported_offers d WHERE d.user_id = u.id)
                      AND NOT EXISTS (SELECT 1 FROM transport_trips t WHERE t.carrier_id = u.id)
                      AND NOT EXISTS (SELECT 1 FROM transport_loads l WHERE l.dealer_id = u.id)
                      AND NOT EXISTS (SELECT 1 FROM transport_contact_reveals c WHERE c.dealer_id = u.id)
                      AND NOT EXISTS (SELECT 1 FROM transport_load_contact_reveals c WHERE c.carrier_id = u.id)
                ),
                verification_tokens AS (DELETE FROM email_verification_tokens WHERE user_id IN (SELECT id FROM doomed)),
                reset_tokens AS (DELETE FROM password_reset_tokens WHERE user_id IN (SELECT id FROM doomed)),
                usage_log AS (DELETE FROM user_analytics_usage WHERE user_id IN (SELECT id FROM doomed)),
                usage_limits AS (DELETE FROM user_usage_limits WHERE user_id IN (SELECT id FROM doomed)),
                plans AS (DELETE FROM user_subscription_plans WHERE user_id IN (SELECT id FROM doomed)),
                configurations AS (DELETE FROM analytics_configurations WHERE user_id IN (SELECT id FROM doomed)),
                cars AS (DELETE FROM dealer_cars WHERE user_id IN (SELECT id FROM doomed)),
                tours AS (DELETE FROM user_onboarding_progress WHERE user_id IN (SELECT id FROM doomed))
                DELETE FROM users WHERE id IN (SELECT id FROM doomed)
                """, new MapSqlParameterSource("days", days));
    }

    /** {@code queried_at} is a TIMESTAMP without a zone, written in UTC, so the cutoff is taken in UTC too. */
    @Override
    @Transactional
    public int deleteAnalyticsUsage(int months) {
        return jdbc.update("""
                DELETE FROM user_analytics_usage
                WHERE queried_at < (now() AT TIME ZONE 'UTC') - make_interval(months => :months)
                """, new MapSqlParameterSource("months", months));
    }

    @Override
    @Transactional
    public int deleteConsumerLeads(int months) {
        return jdbc.update("DELETE FROM consumer_leads WHERE last_requested_at < now() - make_interval(months => :months)",
                new MapSqlParameterSource("months", months));
    }

    /** Stops, load cars and both kinds of contact reveal go by {@code ON DELETE CASCADE} (V38, V45, V47). */
    @Override
    @Transactional
    public int deleteTransportHistory(int months) {
        MapSqlParameterSource params = new MapSqlParameterSource("months", months);
        return jdbc.update("DELETE FROM transport_trips WHERE departure_date < CURRENT_DATE - make_interval(months => :months)", params)
                + jdbc.update("DELETE FROM transport_loads WHERE pickup_to < CURRENT_DATE - make_interval(months => :months)", params);
    }

    /**
     * A listing on sale again has no {@code delisted_at}, so only gone ones are touched. Native,
     * like every bulk write on car_offers, so {@code updated_at} stays as it was.
     */
    @Override
    @Transactional
    public int clearDealerIdentity(int months) {
        return jdbc.update("""
                UPDATE car_offers
                SET dealer_url = NULL, dealer_name = NULL, dealer_location = NULL
                WHERE delisted_at < CURRENT_DATE - make_interval(months => :months)
                  AND (dealer_url IS NOT NULL OR dealer_name IS NOT NULL OR dealer_location IS NOT NULL)
                """, new MapSqlParameterSource("months", months));
    }
}
