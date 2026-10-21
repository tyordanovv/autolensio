package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.EurostatObservation;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.EurostatObservationPort;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
public class EurostatObservationPersistenceAdapter implements EurostatObservationPort {

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    @Transactional
    public void replaceDataset(String dataset, List<EurostatObservation> observations) {
        jdbc.update("DELETE FROM eurostat_observations WHERE dataset = :dataset", new MapSqlParameterSource("dataset", dataset));
        SqlParameterSource[] batch = observations.stream()
                .map(o -> new MapSqlParameterSource()
                        .addValue("dataset", o.dataset())
                        .addValue("geo", o.geo())
                        .addValue("seriesKey", o.seriesKey())
                        .addValue("seriesLabel", o.seriesLabel())
                        .addValue("period", o.period())
                        .addValue("value", o.value()))
                .toArray(SqlParameterSource[]::new);
        jdbc.batchUpdate("""
                INSERT INTO eurostat_observations (dataset, geo, series_key, series_label, period, value)
                VALUES (:dataset, :geo, :seriesKey, :seriesLabel, :period, :value)
                ON CONFLICT (dataset, geo, series_key, period) DO UPDATE SET value = EXCLUDED.value, fetched_at = NOW()
                """, batch);
    }

    @Override
    public List<EurostatObservation> findByDataset(String dataset) {
        return jdbc.query("""
                SELECT dataset, geo, series_key, series_label, period, value
                FROM eurostat_observations WHERE dataset = :dataset
                """, new MapSqlParameterSource("dataset", dataset), (rs, i) -> new EurostatObservation(
                rs.getString("dataset"),
                rs.getString("geo"),
                rs.getString("series_key"),
                rs.getString("series_label"),
                rs.getString("period"),
                rs.getBigDecimal("value")));
    }
}
