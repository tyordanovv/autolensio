package com.autolendio.autolendio_analytics.application.service.govdata;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KaplanMeierTest {

    @Test
    void withoutCensoringItIsTheEmpiricalShare() {
        double[] dur = {5, 10, 20, 40, 60};
        boolean[] sold = {true, true, true, true, true};
        double[] entry = new double[5];

        KaplanMeier.Estimate p30 = KaplanMeier.probabilityBy(dur, sold, entry, 30);

        assertEquals(0.6, p30.probability(), 1e-9);
    }

    @Test
    void liveListingsCountAsAtRiskUntilTheirAgeSoFar() {
        // Two sold by day 10; two still live at 20 and 50 days; one sells at 40.
        double[] dur = {10, 10, 20, 50, 40};
        boolean[] sold = {true, true, false, false, true};
        double[] entry = new double[5];

        // Only the day-10 event falls within 30 days: 1 − 3/5.
        assertEquals(0.4, KaplanMeier.probabilityBy(dur, sold, entry, 30).probability(), 1e-9);
    }

    @Test
    void leftTruncatedListingsAreNotAtRiskBeforeTheyBecameObservable() {
        // The second listing was already 15 days old when coverage started: at day 10 only the first is at risk.
        double[] dur = {10, 60};
        boolean[] sold = {true, false};
        double[] entry = {0, 15};

        assertEquals(1.0, KaplanMeier.probabilityBy(dur, sold, entry, 30).probability(), 1e-9);
    }

    @Test
    void greenwoodErrorMatchesTheClosedFormForOneStep() {
        double[] dur = {5, 50, 50, 50};
        boolean[] sold = {true, false, false, false};
        double[] entry = new double[4];

        KaplanMeier.Estimate p30 = KaplanMeier.probabilityBy(dur, sold, entry, 30);

        // S = 3/4, Var = S² · 1/(4·3)
        assertEquals(0.25, p30.probability(), 1e-9);
        assertEquals(0.75 * Math.sqrt(1.0 / 12), p30.standardError(), 1e-9);
    }
}
