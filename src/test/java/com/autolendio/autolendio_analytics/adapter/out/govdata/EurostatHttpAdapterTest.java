package com.autolendio.autolendio_analytics.adapter.out.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.EurostatObservation;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EurostatHttpAdapterTest {

    /** The shape road_eqs_carage returns: freq × unit × age × geo × time, values keyed by flat row-major index. */
    private static final String JSON_STAT = """
            {
              "id": ["freq", "unit", "age", "geo", "time"],
              "size": [1, 1, 2, 2, 2],
              "dimension": {
                "freq": {"category": {"index": {"A": 0}, "label": {"A": "Annual"}}},
                "unit": {"category": {"index": {"NR": 0}, "label": {"NR": "Number"}}},
                "age":  {"category": {"index": {"TOTAL": 0, "Y_GT20": 1}, "label": {"TOTAL": "Total", "Y_GT20": "Over 20 years"}}},
                "geo":  {"category": {"index": {"BG": 0, "EU27_2020": 1}, "label": {"BG": "Bulgaria", "EU27_2020": "EU"}}},
                "time": {"category": {"index": {"2024": 0, "2025": 1}, "label": {"2024": "2024", "2025": "2025"}}}
              },
              "value": {"0": 3000000, "1": 3100000, "3": 260000000, "5": 1400000}
            }
            """;

    @Test
    void decodesTheFlatIndexIntoGeoPeriodAndSeriesKey() throws Exception {
        List<EurostatObservation> rows = EurostatHttpAdapter.parse("road_eqs_carage", new ObjectMapper().readTree(JSON_STAT));

        assertEquals(4, rows.size());
        EurostatObservation bgOver20 = rows.stream()
                .filter(r -> r.geo().equals("BG") && r.period().equals("2025") && r.seriesKey().contains("age=Y_GT20"))
                .findFirst().orElseThrow();
        assertEquals("age=Y_GT20;freq=A;unit=NR", bgOver20.seriesKey());
        assertEquals("Over 20 years", bgOver20.seriesLabel());
        assertEquals(new BigDecimal("1400000"), bgOver20.value());
        // Index 2 (EU 2024 total) is absent from "value": a missing observation, not a zero.
        assertTrue(rows.stream().noneMatch(r -> r.geo().equals("EU27_2020") && r.period().equals("2024")));
    }
}
