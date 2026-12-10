package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.DimensionCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.EurostatObservation;
import com.autolendio.autolendio_analytics.application.dto.govdata.MarketOverviewView;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelRegistrationsView;
import com.autolendio.autolendio_analytics.application.dto.govdata.MonthlyCount;
import com.autolendio.autolendio_analytics.domain.model.govdata.RegistrationMeasure;
import com.autolendio.autolendio_analytics.domain.model.govdata.VehicleCondition;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.EurostatObservationPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.GovRegistrationQueryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GovMarketQueryServiceTest {

    private static final LocalDate LATEST = LocalDate.of(2026, 9, 1);

    @Mock private GovRegistrationQueryPort queryPort;
    @Mock private EurostatObservationPort eurostat;

    private GovMarketQueryService service;

    @BeforeEach
    void setUp() {
        service = new GovMarketQueryService(queryPort, eurostat, 0.85);
        lenient().when(queryPort.findLatestMonth()).thenReturn(Optional.of(LATEST));
        lenient().when(eurostat.findByDataset(anyString())).thenReturn(List.of());
    }

    private static List<MonthlyCount> months(LocalDate from, LocalDate to, long usedPerMonth) {
        List<MonthlyCount> rows = new ArrayList<>();
        for (LocalDate m = from; !m.isAfter(to); m = m.plusMonths(1)) {
            rows.add(new MonthlyCount(m, VehicleCondition.USED, usedPerMonth));
        }
        return rows;
    }

    @Test
    void modelViewComparesTheLastTwelveMonthsWithTheTwelveBefore() {
        List<MonthlyCount> rows = new ArrayList<>(months(LATEST.minusMonths(23), LATEST.minusMonths(12), 500));
        rows.addAll(months(LATEST.minusMonths(11), LATEST, 600));
        when(queryPort.modelMonthly(eq("vw"), eq("Golf"), any(), eq(0.85))).thenReturn(rows);
        when(queryPort.nationalMonthly(LATEST.minusMonths(23))).thenReturn(List.of(new MonthlyCount(LATEST.minusMonths(23), VehicleCondition.USED, 1)));
        when(queryPort.modelTotals(LATEST.minusMonths(11), LATEST, VehicleCondition.USED, 0.85))
                .thenReturn(List.of(new ModelCount("vw", "Golf", 7200), new ModelCount("vw", "Passat", 4000)));
        when(queryPort.modelByDimension(eq("vw"), eq("Golf"), eq(RegistrationMeasure.FUEL), any(), any(), anyDouble()))
                .thenReturn(List.of(new DimensionCount("ДИЗЕЛ", VehicleCondition.USED, 300),
                        new DimensionCount("ДИЗЕЛ/ЕЛЕКТРИЧЕСТВО", VehicleCondition.USED, 50),
                        new DimensionCount("БЕНЗИН/ЕЛЕКТРИЧЕСТВО", VehicleCondition.USED, 50),
                        new DimensionCount("БЕНЗИН", VehicleCondition.USED, 100),
                        new DimensionCount("ДИЗЕЛ", VehicleCondition.NEW, 999)));
        when(queryPort.modelByDimension(eq("vw"), eq("Golf"), eq(RegistrationMeasure.POWER), any(), any(), anyDouble()))
                .thenReturn(List.of(new DimensionCount("от 75 до 110kw", VehicleCondition.USED, 60),
                        new DimensionCount("до 55 kw", VehicleCondition.USED, 10)));

        ModelRegistrationsView view = service.forModel("vw", "Golf", 24);

        assertEquals(7200, view.usedLast12());
        assertEquals(20, view.usedYoyPct());
        assertEquals(1, view.usedRank());
        assertEquals(2, view.rankedModels());
        assertEquals(24, view.months().size());
        assertEquals(LATEST, view.months().get(23).month());
        // Hybrids of either fuel group together; new registrations stay out of the used-import mix.
        assertEquals("Дизел", view.fuelMix().get(0).label());
        assertEquals(60.0, view.fuelMix().get(0).pct());
        assertEquals(100, view.fuelMix().stream().filter(s -> s.label().equals("Хибрид")).findFirst().orElseThrow().registrations());
        assertEquals(List.of("до 55 kW", "75–110 kW"), view.powerMix().stream().map(s -> s.label()).toList());
    }

    @Test
    void noYearOnYearChangeWithoutAFullPriorYearOfData() {
        when(queryPort.modelMonthly(any(), any(), any(), anyDouble())).thenReturn(months(LATEST.minusMonths(11), LATEST, 600));
        when(queryPort.nationalMonthly(any())).thenReturn(List.of());

        assertNull(service.forModel("vw", "Golf", 24).usedYoyPct());
    }

    @Test
    void moversIgnoreModelsWithASmallBase() {
        when(queryPort.nationalMonthly(any())).thenReturn(List.of());
        when(queryPort.nationalByDimension(eq(RegistrationMeasure.AGE), any(), any())).thenReturn(List.of(
                new DimensionCount("над 10 год.", VehicleCondition.ALL, 540),
                new DimensionCount("до 6 мес.", VehicleCondition.ALL, 200),
                new DimensionCount("над 5 год. до 10 год.", VehicleCondition.ALL, 260)));
        when(queryPort.modelTotals(LATEST.minusMonths(2), LATEST, VehicleCondition.USED, 0.85))
                .thenReturn(List.of(new ModelCount("vw", "Golf", 2400), new ModelCount("Tesla", "Model Y", 900), new ModelCount("Kia", "EV6", 30)));
        when(queryPort.modelTotals(LATEST.minusMonths(5), LATEST.minusMonths(3), VehicleCondition.USED, 0.85))
                .thenReturn(List.of(new ModelCount("vw", "Golf", 2000), new ModelCount("Tesla", "Model Y", 600), new ModelCount("Kia", "EV6", 10)));
        when(queryPort.modelTotals(LATEST.minusMonths(11), LATEST, VehicleCondition.USED, 0.85))
                .thenReturn(List.of(new ModelCount("vw", "Golf", 9000), new ModelCount("Tesla", "Model Y", 3000), new ModelCount("Kia", "EV6", 80)));
        when(eurostat.findByDataset(GovDataIngestService.FLEET_AGE)).thenReturn(List.of(
                obs("BG", "age=TOTAL;freq=A;unit=NR", 1000), obs("BG", "age=Y_GT20;freq=A;unit=NR", 450),
                obs("EU27_2020", "age=TOTAL;freq=A;unit=NR", 1000), obs("EU27_2020", "age=Y_GT20;freq=A;unit=NR", 150)));

        MarketOverviewView view = service.overview(24);

        assertEquals(List.of("Model Y", "Golf"), view.risers().stream().map(m -> m.model()).toList());
        assertEquals(50, view.risers().get(0).changePct());
        assertNull(view.topModels().get(2).changePct(), "EV6 grew 10 → 30, too small a base to call");
        assertEquals(List.of("до 6 мес.", "над 5 год. до 10 год.", "над 10 год."), view.ageAtRegistration().stream().map(s -> s.label()).toList());
        assertEquals(54.0, view.ageAtRegistration().get(2).pct());
        assertEquals(45.0, view.fleet().age().get(0).bgPct());
        assertEquals(15.0, view.fleet().age().get(0).euPct());
    }

    @Test
    void emptyStoreGivesEmptyViewsNotErrors() {
        when(queryPort.findLatestMonth()).thenReturn(Optional.empty());

        assertNull(service.forModel("vw", "Golf", 24).latestMonth());
        assertTrue(service.overview(24).months().isEmpty());
    }

    @Test
    void labelsAreShapedForDisplay() {
        assertEquals("75–110 kW", GovMarketQueryService.powerLabel("от 75 до 110kw"));
        assertEquals("над 245 kW", GovMarketQueryService.powerLabel("над 245kw"));
        assertEquals("Газ (LPG/CNG)", GovMarketQueryService.fuelGroup("БЕНЗИН/ВТЕЧНЕН НЕФТЕН ГАЗ"));
        assertEquals("Електрически", GovMarketQueryService.fuelGroup("ЕЛЕКТРОДВИГАТЕЛ"));
        assertEquals("Стара Загора", GovMarketQueryService.titleCase("СТАРА ЗАГОРА"));
    }

    private static EurostatObservation obs(String geo, String key, long value) {
        return new EurostatObservation(GovDataIngestService.FLEET_AGE, geo, key, "", "2025", BigDecimal.valueOf(value));
    }
}
