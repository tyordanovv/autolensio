package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.RegistrationCell;
import com.autolendio.autolendio_analytics.application.dto.govdata.RegistrationFlow;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Turns two year-to-date tables into the flow between them: current minus previous, per cell.
 *
 * <p>A year-to-date count can shrink when МВР corrects a record (rare: one row in 12.5k between the
 * August and September 2026 snapshots). Such a cell contributes nothing rather than a negative flow,
 * and is counted so the snapshot's notes can say how many were clamped.
 */
final class RegistrationFlowCalculator {

    record Result(List<RegistrationFlow> flows, int clampedCells) {
    }

    private RegistrationFlowCalculator() {
    }

    /** @param previous null for a January snapshot, whose year-to-date counts are already the month's flow */
    static Result diff(Map<RegistrationCell, Integer> current, Map<RegistrationCell, Integer> previous) {
        List<RegistrationFlow> flows = new ArrayList<>();
        int clamped = 0;
        for (Map.Entry<RegistrationCell, Integer> entry : current.entrySet()) {
            int before = previous == null ? 0 : previous.getOrDefault(entry.getKey(), 0);
            int delta = entry.getValue() - before;
            if (delta > 0) {
                flows.add(new RegistrationFlow(entry.getKey(), delta));
            } else if (delta < 0) {
                clamped++;
            }
        }
        if (previous != null) {
            for (RegistrationCell cell : previous.keySet()) {
                if (!current.containsKey(cell)) {
                    clamped++;
                }
            }
        }
        return new Result(flows, clamped);
    }
}
