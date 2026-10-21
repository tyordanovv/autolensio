package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.MarketSignalRun;
import com.autolendio.autolendio_analytics.application.dto.govdata.MarketTrendsView;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelSignalView;
import com.autolendio.autolendio_analytics.domain.model.govdata.DepthTier;
import com.autolendio.autolendio_analytics.domain.model.govdata.ImportTrend;
import com.autolendio.autolendio_analytics.domain.model.govdata.MarketSignal;
import com.autolendio.autolendio_analytics.domain.model.govdata.SignalConfidence;
import com.autolendio.autolendio_analytics.domain.model.govdata.SignalExclusion;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.MarketSignalPort;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** market_signal_runs and market_signals over plain JDBC, like the rest of govdata. */
@Component
@RequiredArgsConstructor
public class MarketSignalPersistenceAdapter implements MarketSignalPort {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    @Transactional
    public MarketSignalRun save(MarketSignalRun run) {
        Long id = jdbc.queryForObject("""
                INSERT INTO market_signal_runs
                    (as_of, imports_from, imports_to, market_p30_pct, median_mds_days, national_used_12m,
                     national_trend_pct, models_evaluated, trigger, trends, computed_at)
                VALUES (:asOf, :importsFrom, :importsTo, :marketP30, :medianMds, :nationalUsed,
                        :nationalTrend, :modelsEvaluated, :trigger, CAST(:trends AS jsonb), :computedAt)
                RETURNING id
                """, new MapSqlParameterSource()
                .addValue("asOf", Date.valueOf(run.asOf()))
                .addValue("importsFrom", Date.valueOf(run.importsFrom()))
                .addValue("importsTo", Date.valueOf(run.importsTo()))
                .addValue("marketP30", run.marketP30Pct())
                .addValue("medianMds", run.medianMdsDays())
                .addValue("nationalUsed", run.nationalUsed12m())
                .addValue("nationalTrend", run.nationalTrendPct())
                .addValue("modelsEvaluated", run.modelsEvaluated())
                .addValue("trigger", run.trigger())
                .addValue("trends", toJson(run.trends()))
                .addValue("computedAt", Timestamp.from(run.computedAt())), Long.class);

        jdbc.batchUpdate("""
                INSERT INTO market_signals
                    (run_id, make, model, used_imports_12m, used_imports_prev_12m, import_trend_pct, import_trend,
                     active_count, sold_90d, str90_pct, p30_pct, p30_se_pct, mds_days, stale90_pct,
                     supply_cover_months, depth_tier, signal, confidence, signal_28d_ago, exclusion,
                     scope_floor_year, coverage_start)
                VALUES (:runId, :make, :model, :used12, :usedPrev12, :trendPct, :trend,
                        :active, :sold90, :str90, :p30, :p30Se, :mds, :stale90,
                        :cover, :tier, :signal, :confidence, :signal28dAgo, :exclusion,
                        :floor, :coverageStart)
                """, run.models().stream().map(m -> row(id, m)).toArray(SqlParameterSource[]::new));

        return new MarketSignalRun(id, run.asOf(), run.importsFrom(), run.importsTo(), run.marketP30Pct(),
                run.medianMdsDays(), run.nationalUsed12m(), run.nationalTrendPct(), run.modelsEvaluated(),
                run.trigger(), run.trends(), run.computedAt(), run.models());
    }

    @Override
    public Optional<MarketSignalRun> findLatest() {
        List<MarketSignalRun> runs = jdbc.query("SELECT * FROM market_signal_runs ORDER BY as_of DESC LIMIT 1",
                (rs, i) -> run(rs, this::models));
        return runs.stream().findFirst();
    }

    @Override
    public boolean existsForAsOf(LocalDate asOf) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM market_signal_runs WHERE as_of = :asOf",
                new MapSqlParameterSource("asOf", Date.valueOf(asOf)), Integer.class);
        return count != null && count > 0;
    }

    @Override
    public List<MarketSignalRun> findRecent(int limit) {
        return jdbc.query("SELECT * FROM market_signal_runs ORDER BY as_of DESC LIMIT :limit",
                new MapSqlParameterSource("limit", limit), (rs, i) -> run(rs, id -> List.of()));
    }

    private List<ModelSignalView> models(long runId) {
        return jdbc.query("SELECT * FROM market_signals WHERE run_id = :runId ORDER BY make, model",
                new MapSqlParameterSource("runId", runId), (rs, i) -> new ModelSignalView(
                        rs.getString("make"),
                        rs.getString("model"),
                        rs.getLong("used_imports_12m"),
                        rs.getLong("used_imports_prev_12m"),
                        dbl(rs, "import_trend_pct"),
                        enumOf(ImportTrend.class, rs.getString("import_trend")),
                        rs.getInt("active_count"),
                        rs.getInt("sold_90d"),
                        dbl(rs, "str90_pct"),
                        dbl(rs, "p30_pct"),
                        dbl(rs, "p30_se_pct"),
                        integer(rs, "mds_days"),
                        dbl(rs, "stale90_pct"),
                        dbl(rs, "supply_cover_months"),
                        enumOf(DepthTier.class, rs.getString("depth_tier")),
                        enumOf(MarketSignal.class, rs.getString("signal")),
                        enumOf(SignalConfidence.class, rs.getString("confidence")),
                        enumOf(MarketSignal.class, rs.getString("signal_28d_ago")),
                        enumOf(SignalExclusion.class, rs.getString("exclusion")),
                        integer(rs, "scope_floor_year"),
                        rs.getDate("coverage_start") == null ? null : rs.getDate("coverage_start").toLocalDate()));
    }

    private static MarketSignalRun run(ResultSet rs, Function<Long, List<ModelSignalView>> models) throws SQLException {
        long id = rs.getLong("id");
        return new MarketSignalRun(
                id,
                rs.getDate("as_of").toLocalDate(),
                rs.getDate("imports_from").toLocalDate(),
                rs.getDate("imports_to").toLocalDate(),
                dbl(rs, "market_p30_pct"),
                integer(rs, "median_mds_days"),
                rs.getLong("national_used_12m"),
                dbl(rs, "national_trend_pct"),
                rs.getInt("models_evaluated"),
                rs.getString("trigger"),
                fromJson(rs.getString("trends")),
                rs.getTimestamp("computed_at").toInstant(),
                models.apply(id));
    }

    private static MapSqlParameterSource row(long runId, ModelSignalView m) {
        return new MapSqlParameterSource()
                .addValue("runId", runId)
                .addValue("make", m.make())
                .addValue("model", m.model())
                .addValue("used12", m.usedImports12m())
                .addValue("usedPrev12", m.usedImportsPrev12m())
                .addValue("trendPct", m.importTrendPct())
                .addValue("trend", name(m.importTrend()))
                .addValue("active", m.activeCount())
                .addValue("sold90", m.sold90d())
                .addValue("str90", m.str90Pct())
                .addValue("p30", m.p30Pct())
                .addValue("p30Se", m.p30SePct())
                .addValue("mds", m.mdsDays())
                .addValue("stale90", m.stale90Pct())
                .addValue("cover", m.supplyCoverMonths())
                .addValue("tier", name(m.depthTier()))
                .addValue("signal", name(m.signal()))
                .addValue("confidence", name(m.confidence()))
                .addValue("signal28dAgo", name(m.signal28dAgo()))
                .addValue("exclusion", name(m.exclusion()))
                .addValue("floor", m.scopeFloorYear())
                .addValue("coverageStart", m.coverageStart() == null ? null : Date.valueOf(m.coverageStart()));
    }

    private static String toJson(MarketTrendsView trends) {
        try {
            return trends == null ? null : MAPPER.writeValueAsString(trends);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise market trends", e);
        }
    }

    private static MarketTrendsView fromJson(String json) {
        if (json == null) {
            return MarketTrendsView.empty();
        }
        try {
            return MAPPER.readValue(json, MarketTrendsView.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot read stored market trends", e);
        }
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }

    private static <E extends Enum<E>> E enumOf(Class<E> type, String value) {
        return value == null ? null : Enum.valueOf(type, value);
    }

    private static Double dbl(ResultSet rs, String column) throws SQLException {
        double v = rs.getDouble(column);
        return rs.wasNull() ? null : v;
    }

    private static Integer integer(ResultSet rs, String column) throws SQLException {
        int v = rs.getInt(column);
        return rs.wasNull() ? null : v;
    }
}
