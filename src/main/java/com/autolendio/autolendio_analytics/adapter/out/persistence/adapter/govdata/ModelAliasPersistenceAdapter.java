package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.RawModelKey;
import com.autolendio.autolendio_analytics.application.dto.govdata.RawModelVolume;
import com.autolendio.autolendio_analytics.domain.model.govdata.AliasStatus;
import com.autolendio.autolendio_analytics.domain.model.govdata.ModelAlias;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.ModelAliasPort;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ModelAliasPersistenceAdapter implements ModelAliasPort {

    private static final int BATCH = 1000;

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public Optional<ModelAlias> find(String makeRaw, String modelRaw) {
        return jdbc.query("SELECT * FROM gov_model_aliases WHERE make_raw = :makeRaw AND model_raw = :modelRaw",
                        new MapSqlParameterSource().addValue("makeRaw", makeRaw).addValue("modelRaw", modelRaw),
                        ModelAliasPersistenceAdapter::alias)
                .stream().findFirst();
    }

    @Override
    public List<ModelAlias> findByStatuses(Collection<AliasStatus> statuses) {
        if (statuses.isEmpty()) {
            return List.of();
        }
        return jdbc.query("SELECT * FROM gov_model_aliases WHERE status IN (:statuses)",
                new MapSqlParameterSource("statuses", statuses.stream().map(Enum::name).toList()),
                ModelAliasPersistenceAdapter::alias);
    }

    @Override
    @Transactional
    public void saveAll(Collection<ModelAlias> aliases) {
        List<SqlParameterSource> batch = new ArrayList<>();
        for (ModelAlias a : aliases) {
            batch.add(new MapSqlParameterSource()
                    .addValue("makeRaw", a.makeRaw())
                    .addValue("modelRaw", a.modelRaw())
                    .addValue("make", a.make())
                    .addValue("model", a.model())
                    .addValue("status", a.status().name())
                    .addValue("method", a.method())
                    .addValue("confidence", a.confidence())
                    .addValue("reviewedBy", a.reviewedBy())
                    .addValue("reviewedAt", a.reviewedAt() == null ? null : Timestamp.from(a.reviewedAt())));
            if (batch.size() == BATCH) {
                upsert(batch);
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            upsert(batch);
        }
    }

    private void upsert(List<SqlParameterSource> batch) {
        jdbc.batchUpdate("""
                INSERT INTO gov_model_aliases (make_raw, model_raw, make, model, status, method, confidence, reviewed_by, reviewed_at)
                VALUES (:makeRaw, :modelRaw, :make, :model, :status, :method, :confidence, :reviewedBy, :reviewedAt)
                ON CONFLICT (make_raw, model_raw) DO UPDATE SET
                    make = EXCLUDED.make,
                    model = EXCLUDED.model,
                    status = EXCLUDED.status,
                    method = EXCLUDED.method,
                    confidence = EXCLUDED.confidence,
                    reviewed_by = EXCLUDED.reviewed_by,
                    reviewed_at = EXCLUDED.reviewed_at,
                    updated_at = NOW()
                """, batch.toArray(SqlParameterSource[]::new));
    }

    @Override
    public List<RawModelKey> findRawModelsWithoutAlias() {
        return jdbc.query("""
                SELECT DISTINCT f.make_raw, f.model_raw
                FROM gov_registration_flows f
                WHERE f.measure = 'FIRST_REG'
                  AND NOT EXISTS (SELECT 1 FROM gov_model_aliases a WHERE a.make_raw = f.make_raw AND a.model_raw = f.model_raw)
                """, (rs, i) -> new RawModelKey(rs.getString("make_raw"), rs.getString("model_raw")));
    }

    /**
     * The status and search filters are appended as literal SQL rather than bound as nullable parameters:
     * the ":status IS NULL OR ..." form relies on type inference for an untyped null, which PostgreSQL rejects.
     */
    @Override
    public List<RawModelVolume> findWithVolume(AliasStatus status, String query, java.time.LocalDate fromMonth,
                                               java.time.LocalDate toMonth, int limit, int offset) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("fromMonth", Date.valueOf(fromMonth))
                .addValue("toMonth", Date.valueOf(toMonth))
                .addValue("limit", limit)
                .addValue("offset", offset);
        StringBuilder where = new StringBuilder("WHERE 1 = 1");
        if (status != null) {
            where.append(" AND a.status = :status");
            params.addValue("status", status.name());
        }
        if (query != null) {
            where.append(" AND (lower(v.make_raw) LIKE :q OR lower(v.model_raw) LIKE :q OR lower(coalesce(a.model, '')) LIKE :q)");
            params.addValue("q", "%" + query.toLowerCase(Locale.ROOT) + "%");
        }
        return jdbc.query("""
                WITH v AS (
                    SELECT make_raw, model_raw, SUM(registrations) AS registrations
                    FROM gov_registration_flows
                    WHERE measure = 'FIRST_REG' AND vehicle_condition IN ('NEW', 'USED')
                      AND month BETWEEN :fromMonth AND :toMonth
                    GROUP BY make_raw, model_raw
                )
                SELECT v.make_raw, v.model_raw, v.registrations, a.status, a.make, a.model, a.method, a.confidence
                FROM v
                LEFT JOIN gov_model_aliases a ON a.make_raw = v.make_raw AND a.model_raw = v.model_raw
                %s
                ORDER BY v.registrations DESC, v.make_raw, v.model_raw
                LIMIT :limit OFFSET :offset
                """.formatted(where), params, (rs, i) -> new RawModelVolume(
                rs.getString("make_raw"),
                rs.getString("model_raw"),
                rs.getLong("registrations"),
                rs.getString("status") == null ? null : AliasStatus.valueOf(rs.getString("status")),
                rs.getString("make"),
                rs.getString("model"),
                rs.getString("method"),
                rs.getDouble("confidence")));
    }

    private static ModelAlias alias(ResultSet rs, int row) throws SQLException {
        Timestamp reviewedAt = rs.getTimestamp("reviewed_at");
        return new ModelAlias(
                rs.getString("make_raw"),
                rs.getString("model_raw"),
                rs.getString("make"),
                rs.getString("model"),
                AliasStatus.valueOf(rs.getString("status")),
                rs.getString("method"),
                rs.getDouble("confidence"),
                rs.getString("reviewed_by"),
                reviewedAt == null ? null : reviewedAt.toInstant());
    }
}
