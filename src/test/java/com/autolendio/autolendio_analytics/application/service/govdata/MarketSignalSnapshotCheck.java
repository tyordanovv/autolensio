package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.govdata.GovRegistrationPersistenceAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.govdata.MarketListingPersistenceAdapter;
import com.autolendio.autolendio_analytics.application.dto.govdata.MarketSignalRun;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelSignalView;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.MarketSignalPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;

import static org.mockito.Mockito.mock;

/** Throwaway: runs the real computation against a snapshot DB. Not part of the suite. */
class MarketSignalSnapshotCheck {

    @Test
    void run() throws Exception {
        String db = System.getProperty("snapDb", "analysis_gov");
        LocalDate asOf = LocalDate.parse(System.getProperty("asOf", "2026-07-07"));
        DriverManagerDataSource ds = new DriverManagerDataSource("jdbc:postgresql://localhost:5439/" + db, "postgres", "postgres");
        NamedParameterJdbcTemplate jdbc = new NamedParameterJdbcTemplate(ds);
        MarketSignalService service = new MarketSignalService(new GovRegistrationPersistenceAdapter(jdbc),
                new MarketListingPersistenceAdapter(jdbc), mock(MarketSignalPort.class), MarketSignalPolicy.defaults(),
                0.85, Clock.systemUTC());
        MarketSignalRun run = service.compute(asOf, false, "CHECK");
        Path out = Path.of(System.getProperty("out", "target/market-signals-check.csv"));
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(out, StandardCharsets.UTF_8))) {
            w.println("make,model,used12,usedPrev12,trendPct,trend,active,sold90,str90,p30,p30se,mds,stale90,cover,tier,signal,confidence,signal28,exclusion,floor,coverageStart");
            for (ModelSignalView m : run.models()) {
                w.println(String.join(",", m.make(), m.model(), s(m.usedImports12m()), s(m.usedImportsPrev12m()),
                        s(m.importTrendPct()), s(m.importTrend()), s(m.activeCount()), s(m.sold90d()), s(m.str90Pct()),
                        s(m.p30Pct()), s(m.p30SePct()), s(m.mdsDays()), s(m.stale90Pct()), s(m.supplyCoverMonths()),
                        s(m.depthTier()), s(m.signal()), s(m.confidence()), s(m.signal28dAgo()), s(m.exclusion()),
                        s(m.scopeFloorYear()), s(m.coverageStart())));
            }
        }
        Files.writeString(Path.of(out + ".run.json"), new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(
                java.util.Map.of("asOf", run.asOf().toString(), "importsFrom", run.importsFrom().toString(),
                        "importsTo", run.importsTo().toString(), "marketP30", String.valueOf(run.marketP30Pct()),
                        "medianMds", String.valueOf(run.medianMdsDays()), "nationalUsed12m", run.nationalUsed12m(),
                        "nationalTrendPct", String.valueOf(run.nationalTrendPct()), "evaluated", run.modelsEvaluated(),
                        "trends", run.trends())));
    }

    private static String s(Object o) {
        return o == null ? "" : o.toString();
    }
}
