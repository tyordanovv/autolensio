package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.RegistrationCell;
import com.autolendio.autolendio_analytics.application.dto.govdata.RegistrationFlow;
import com.autolendio.autolendio_analytics.domain.model.govdata.RegistrationMeasure;
import com.autolendio.autolendio_analytics.domain.model.govdata.VehicleCondition;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationFlowCalculatorTest {

    private static final RegistrationCell GOLF = new RegistrationCell(RegistrationMeasure.FIRST_REG, "ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", VehicleCondition.USED, "");
    private static final RegistrationCell RAV4 = new RegistrationCell(RegistrationMeasure.FIRST_REG, "ТОЙОТА", "ТОЙОТА РАВ 4", VehicleCondition.USED, "");
    private static final RegistrationCell PASSAT = new RegistrationCell(RegistrationMeasure.FIRST_REG, "ФОЛКСВАГЕН", "ФОЛКСВАГЕН ПАСАТ", VehicleCondition.USED, "");

    @Test
    void monthIsTheDifferenceBetweenTwoYearToDateSnapshots() {
        // August and September 2026 snapshots: Golf 6051 → 6794, RAV 4 1807 → 2021.
        var result = RegistrationFlowCalculator.diff(Map.of(GOLF, 6794, RAV4, 2021), Map.of(GOLF, 6051, RAV4, 1807));

        assertEquals(Map.of(GOLF, 743, RAV4, 214), result.flows().stream()
                .collect(java.util.stream.Collectors.toMap(RegistrationFlow::cell, RegistrationFlow::registrations)));
        assertEquals(0, result.clampedCells());
    }

    @Test
    void januaryNeedsNoPreviousSnapshot() {
        var result = RegistrationFlowCalculator.diff(Map.of(GOLF, 700), null);

        assertEquals(1, result.flows().size());
        assertEquals(700, result.flows().get(0).registrations());
    }

    @Test
    void correctionsThatShrinkACellAreClampedAndCounted() {
        var result = RegistrationFlowCalculator.diff(Map.of(GOLF, 100, RAV4, 50), Map.of(GOLF, 100, RAV4, 52, PASSAT, 3));

        assertTrue(result.flows().isEmpty());
        assertEquals(2, result.clampedCells());
    }
}
