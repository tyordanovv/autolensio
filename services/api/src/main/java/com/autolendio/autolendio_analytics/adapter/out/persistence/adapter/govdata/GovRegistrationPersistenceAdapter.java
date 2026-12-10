package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.DimensionCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.MonthlyCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.RegistrationCell;
import com.autolendio.autolendio_analytics.application.dto.govdata.RegistrationFlow;
import com.autolendio.autolendio_analytics.application.dto.govdata.SnapshotRecord;
import com.autolendio.autolendio_analytics.domain.model.govdata.RegistrationMeasure;
import com.autolendio.autolendio_analytics.domain.model.govdata.VehicleCondition;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.GovRegistrationCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.GovRegistrationQueryPort;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * gov_source_snapshots and gov_registration_flows, over plain JDBC: a month of flows is tens of thousands
 * of rows written in one go, which is batch-insert work, not entity work.
 */
@Component
@RequiredArgsConstructor
public class GovRegistrationPersistenceAdapter implements GovRegistrationCommandPort, GovRegistrationQueryPort {

    private static final int BATCH = 1000;
    private static final int MAKE_LEN = 120;
    private static final int MODEL_LEN = 200;
    private static final int DIMENSION_LEN = 120;

    /** The alias rule every per-model read applies: an admin's confirmation, or a confident auto-suggestion. */
    private static final String ALIAS_COUNTS = "(a.status = 'CONFIRMED' OR (a.status = 'SUGGESTED' AND a.confidence >= :minConfidence))";

    private final NamedParameterJdbcTemplate jdbc;

    // ── command ─────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public SnapshotRecord saveIngestedSnapshot(SnapshotRecord snapshot, YearMonth month, int monthsCovered,
                                               Set<RegistrationMeasure> measures, Collection<RegistrationFlow> flows) {
        long snapshotId = upsertSnapshot(snapshot);
        LocalDate monthStart = month.atDay(1);

        if (!measures.isEmpty()) {
            jdbc.update("DELETE FROM gov_registration_flows WHERE month = :month AND measure IN (:measures)",
                    new MapSqlParameterSource()
                            .addValue("month", Date.valueOf(monthStart))
                            .addValue("measures", measures.stream().map(Enum::name).toList()));
        }

        List<SqlParameterSource> batch = new ArrayList<>();
        for (Map.Entry<RegistrationCell, Integer> entry : mergeTruncated(flows).entrySet()) {
            RegistrationCell cell = entry.getKey();
            batch.add(new MapSqlParameterSource()
                    .addValue("month", Date.valueOf(monthStart))
                    .addValue("monthsCovered", monthsCovered)
                    .addValue("measure", cell.measure().name())
                    .addValue("makeRaw", cell.makeRaw())
                    .addValue("modelRaw", cell.modelRaw())
                    .addValue("condition", cell.condition().name())
                    .addValue("dimension", cell.dimension())
                    .addValue("registrations", entry.getValue())
                    .addValue("snapshotId", snapshotId));
            if (batch.size() == BATCH) {
                insertFlows(batch);
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            insertFlows(batch);
        }
        return withId(snapshot, snapshotId);
    }

    @Override
    @Transactional
    public void saveSnapshotOutcome(SnapshotRecord snapshot) {
        upsertSnapshot(snapshot);
    }

    private void insertFlows(List<SqlParameterSource> batch) {
        jdbc.batchUpdate("""
                INSERT INTO gov_registration_flows
                    (month, months_covered, measure, make_raw, model_raw, vehicle_condition, dimension, registrations, snapshot_id)
                VALUES (:month, :monthsCovered, :measure, :makeRaw, :modelRaw, :condition, :dimension, :registrations, :snapshotId)
                """, batch.toArray(SqlParameterSource[]::new));
    }

    private long upsertSnapshot(SnapshotRecord s) {
        Long id = jdbc.queryForObject("""
                INSERT INTO gov_source_snapshots
                    (source, dataset_uri, dataset_name, dataset_updated_at, period_from, period_to, status, flow_rows, notes, ingested_at)
                VALUES (:source, :uri, :name, :updatedAt, :from, :to, :status, :flowRows, :notes, NOW())
                ON CONFLICT (source, dataset_uri) DO UPDATE SET
                    dataset_name = EXCLUDED.dataset_name,
                    dataset_updated_at = EXCLUDED.dataset_updated_at,
                    period_from = EXCLUDED.period_from,
                    period_to = EXCLUDED.period_to,
                    status = EXCLUDED.status,
                    flow_rows = EXCLUDED.flow_rows,
                    notes = EXCLUDED.notes,
                    ingested_at = NOW()
                RETURNING id
                """, new MapSqlParameterSource()
                .addValue("source", s.source())
                .addValue("uri", s.datasetUri())
                .addValue("name", s.datasetName())
                .addValue("updatedAt", s.datasetUpdatedAt() == null ? null : Timestamp.from(s.datasetUpdatedAt()))
                .addValue("from", s.periodFrom() == null ? null : Date.valueOf(s.periodFrom()))
                .addValue("to", s.periodTo() == null ? null : Date.valueOf(s.periodTo()))
                .addValue("status", s.status().name())
                .addValue("flowRows", s.flowRows())
                .addValue("notes", s.notes()), Long.class);
        return id == null ? 0 : id;
    }

    /**
     * Truncates raw strings to their column widths and merges cells that collide afterwards, so an
     * over-long free-text model name can never break the primary key of a whole month's insert.
     */
    private static Map<RegistrationCell, Integer> mergeTruncated(Collection<RegistrationFlow> flows) {
        Map<RegistrationCell, Integer> merged = new LinkedHashMap<>();
        for (RegistrationFlow flow : flows) {
            RegistrationCell c = flow.cell();
            RegistrationCell key = new RegistrationCell(c.measure(), cut(c.makeRaw(), MAKE_LEN), cut(c.modelRaw(), MODEL_LEN),
                    c.condition(), cut(c.dimension(), DIMENSION_LEN));
            merged.merge(key, flow.registrations(), Integer::sum);
        }
        return merged;
    }

    private static String cut(String value, int max) {
        String v = value == null ? "" : value;
        return v.length() <= max ? v : v.substring(0, max);
    }

    // ── query ───────────────────────────────────────────────────────────────

    @Override
    public Optional<LocalDate> findLatestMonth() {
        LocalDate latest = jdbc.query("SELECT MAX(month) FROM gov_registration_flows WHERE measure = 'FIRST_REG'",
                rs -> rs.next() && rs.getDate(1) != null ? rs.getDate(1).toLocalDate() : null);
        return Optional.ofNullable(latest);
    }

    @Override
    public List<MonthlyCount> modelMonthly(String make, String model, LocalDate fromMonth, double minConfidence) {
        return jdbc.query("""
                SELECT f.month, f.vehicle_condition, SUM(f.registrations) AS registrations
                FROM gov_registration_flows f
                JOIN gov_model_aliases a ON a.make_raw = f.make_raw AND a.model_raw = f.model_raw
                WHERE f.measure = 'FIRST_REG'
                  AND lower(a.make) = lower(:make) AND lower(a.model) = lower(:model)
                  AND %s
                  AND f.month >= :fromMonth
                GROUP BY f.month, f.vehicle_condition
                ORDER BY f.month
                """.formatted(ALIAS_COUNTS), modelParams(make, model, minConfidence).addValue("fromMonth", Date.valueOf(fromMonth)),
                GovRegistrationPersistenceAdapter::monthlyCount);
    }

    @Override
    public List<DimensionCount> modelByDimension(String make, String model, RegistrationMeasure measure,
                                                 LocalDate fromMonth, LocalDate toMonth, double minConfidence) {
        return jdbc.query("""
                SELECT f.dimension, f.vehicle_condition, SUM(f.registrations) AS registrations
                FROM gov_registration_flows f
                JOIN gov_model_aliases a ON a.make_raw = f.make_raw AND a.model_raw = f.model_raw
                WHERE f.measure = :measure
                  AND lower(a.make) = lower(:make) AND lower(a.model) = lower(:model)
                  AND %s
                  AND f.month BETWEEN :fromMonth AND :toMonth
                GROUP BY f.dimension, f.vehicle_condition
                """.formatted(ALIAS_COUNTS), modelParams(make, model, minConfidence)
                        .addValue("measure", measure.name())
                        .addValue("fromMonth", Date.valueOf(fromMonth))
                        .addValue("toMonth", Date.valueOf(toMonth)),
                GovRegistrationPersistenceAdapter::dimensionCount);
    }

    @Override
    public int countAliases(String make, String model, double minConfidence) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM gov_model_aliases a
                WHERE lower(a.make) = lower(:make) AND lower(a.model) = lower(:model) AND %s
                """.formatted(ALIAS_COUNTS), modelParams(make, model, minConfidence), Integer.class);
        return count == null ? 0 : count;
    }

    @Override
    public List<MonthlyCount> nationalMonthly(LocalDate fromMonth) {
        return jdbc.query("""
                SELECT month, vehicle_condition, SUM(registrations) AS registrations
                FROM gov_registration_flows
                WHERE measure = 'FIRST_REG' AND month >= :fromMonth
                GROUP BY month, vehicle_condition
                ORDER BY month
                """, new MapSqlParameterSource("fromMonth", Date.valueOf(fromMonth)),
                GovRegistrationPersistenceAdapter::monthlyCount);
    }

    @Override
    public List<DimensionCount> nationalByDimension(RegistrationMeasure measure, LocalDate fromMonth, LocalDate toMonth) {
        return jdbc.query("""
                SELECT dimension, vehicle_condition, SUM(registrations) AS registrations
                FROM gov_registration_flows
                WHERE measure = :measure AND month BETWEEN :fromMonth AND :toMonth
                GROUP BY dimension, vehicle_condition
                """, new MapSqlParameterSource()
                        .addValue("measure", measure.name())
                        .addValue("fromMonth", Date.valueOf(fromMonth))
                        .addValue("toMonth", Date.valueOf(toMonth)),
                GovRegistrationPersistenceAdapter::dimensionCount);
    }

    @Override
    public List<ModelCount> modelTotals(LocalDate fromMonth, LocalDate toMonth, VehicleCondition condition, double minConfidence) {
        return jdbc.query("""
                SELECT a.make, a.model, SUM(f.registrations) AS registrations
                FROM gov_registration_flows f
                JOIN gov_model_aliases a ON a.make_raw = f.make_raw AND a.model_raw = f.model_raw
                WHERE f.measure = 'FIRST_REG'
                  AND f.vehicle_condition = :condition
                  AND f.month BETWEEN :fromMonth AND :toMonth
                  AND %s
                GROUP BY a.make, a.model
                ORDER BY registrations DESC, a.make, a.model
                """.formatted(ALIAS_COUNTS), new MapSqlParameterSource()
                        .addValue("condition", condition.name())
                        .addValue("fromMonth", Date.valueOf(fromMonth))
                        .addValue("toMonth", Date.valueOf(toMonth))
                        .addValue("minConfidence", minConfidence),
                (rs, i) -> new ModelCount(rs.getString("make"), rs.getString("model"), rs.getLong("registrations")));
    }

    @Override
    public Set<String> findMappedModelKeys(double minConfidence) {
        return new HashSet<>(jdbc.queryForList("""
                SELECT DISTINCT lower(a.make) || '|' || lower(a.model) FROM gov_model_aliases a WHERE %s
                """.formatted(ALIAS_COUNTS), new MapSqlParameterSource("minConfidence", minConfidence), String.class));
    }

    @Override
    public Map<LocalDate, Long> nationalUsedSingleMonths() {
        Map<LocalDate, Long> out = new LinkedHashMap<>();
        jdbc.query("""
                SELECT month, SUM(registrations) AS registrations
                FROM gov_registration_flows
                WHERE measure = 'FIRST_REG' AND vehicle_condition = 'USED' AND months_covered = 1
                GROUP BY month
                ORDER BY month
                """, rs -> {
            out.put(rs.getDate("month").toLocalDate(), rs.getLong("registrations"));
        });
        return out;
    }

    @Override
    public List<DimensionCount> nationalUsedByFuel(LocalDate fromMonth, LocalDate toMonth) {
        return jdbc.query("""
                SELECT f.dimension, f.vehicle_condition, SUM(f.registrations) AS registrations
                FROM gov_registration_flows f
                WHERE f.measure = 'FUEL' AND f.vehicle_condition = 'USED'
                  AND f.month BETWEEN :fromMonth AND :toMonth
                  AND EXISTS (SELECT 1 FROM gov_registration_flows r
                              WHERE r.measure = 'FIRST_REG' AND r.make_raw = f.make_raw AND r.model_raw = f.model_raw)
                GROUP BY f.dimension, f.vehicle_condition
                """, new MapSqlParameterSource()
                        .addValue("fromMonth", Date.valueOf(fromMonth))
                        .addValue("toMonth", Date.valueOf(toMonth)),
                GovRegistrationPersistenceAdapter::dimensionCount);
    }

    @Override
    public List<Integer> completeYears(RegistrationMeasure measure) {
        return jdbc.queryForList("""
                SELECT EXTRACT(YEAR FROM month)::int AS year
                FROM gov_registration_flows
                WHERE measure = :measure AND months_covered = 1
                GROUP BY 1
                HAVING COUNT(DISTINCT month) = 12
                ORDER BY 1
                """, new MapSqlParameterSource("measure", measure.name()), Integer.class);
    }

    @Override
    public Set<String> findIngestedDatasetUris(String source) {
        return new HashSet<>(jdbc.queryForList(
                "SELECT dataset_uri FROM gov_source_snapshots WHERE source = :source AND status = 'INGESTED'",
                new MapSqlParameterSource("source", source), String.class));
    }

    @Override
    public List<SnapshotRecord> findRecentSnapshots(int limit) {
        return jdbc.query("""
                SELECT * FROM gov_source_snapshots
                ORDER BY period_to DESC NULLS LAST, ingested_at DESC
                LIMIT :limit
                """, new MapSqlParameterSource("limit", limit), (rs, i) -> new SnapshotRecord(
                rs.getLong("id"),
                rs.getString("source"),
                rs.getString("dataset_uri"),
                rs.getString("dataset_name"),
                instant(rs, "dataset_updated_at"),
                date(rs, "period_from"),
                date(rs, "period_to"),
                SnapshotRecord.Status.valueOf(rs.getString("status")),
                rs.getInt("flow_rows"),
                rs.getString("notes"),
                instant(rs, "ingested_at")));
    }

    // ── mapping ─────────────────────────────────────────────────────────────

    private static MapSqlParameterSource modelParams(String make, String model, double minConfidence) {
        return new MapSqlParameterSource()
                .addValue("make", make)
                .addValue("model", model)
                .addValue("minConfidence", minConfidence);
    }

    private static MonthlyCount monthlyCount(ResultSet rs, int row) throws SQLException {
        return new MonthlyCount(rs.getDate("month").toLocalDate(),
                VehicleCondition.valueOf(rs.getString("vehicle_condition")), rs.getLong("registrations"));
    }

    private static DimensionCount dimensionCount(ResultSet rs, int row) throws SQLException {
        return new DimensionCount(rs.getString("dimension"),
                VehicleCondition.valueOf(rs.getString("vehicle_condition")), rs.getLong("registrations"));
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toInstant();
    }

    private static LocalDate date(ResultSet rs, String column) throws SQLException {
        Date d = rs.getDate(column);
        return d == null ? null : d.toLocalDate();
    }

    private static SnapshotRecord withId(SnapshotRecord s, long id) {
        return new SnapshotRecord(id, s.source(), s.datasetUri(), s.datasetName(), s.datasetUpdatedAt(), s.periodFrom(),
                s.periodTo(), s.status(), s.flowRows(), s.notes(), s.ingestedAt());
    }
}
