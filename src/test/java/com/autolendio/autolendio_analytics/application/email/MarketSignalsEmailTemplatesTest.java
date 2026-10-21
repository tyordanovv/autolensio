package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.dto.govdata.SeasonalFactor;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarketSignalsEmailTemplatesTest {

    private static List<SeasonalFactor> calendar(double... factors) {
        List<SeasonalFactor> out = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            out.add(new SeasonalFactor(i + 1, factors[i]));
        }
        return out;
    }

    private static final List<SeasonalFactor> BG = calendar(
            0.97, 0.89, 0.97, 0.98, 0.99, 1.04, 1.17, 1.14, 0.95, 1.04, 0.96, 0.92);

    @Test
    void tipsAboutTheSummerPeakBeforeIt() {
        String tip = MarketSignalsEmailTemplates.seasonTip(LocalDate.of(2026, 6, 3), BG);

        assertTrue(tip.contains("юли") && tip.contains("17%"), tip);
    }

    @Test
    void warnsAboutAWeakMonthAhead() {
        String tip = MarketSignalsEmailTemplates.seasonTip(LocalDate.of(2026, 11, 3), BG);

        assertTrue(tip.startsWith("Декември") && tip.contains("8%"), tip);
    }

    @Test
    void looksTwoMonthsAheadWhenNextMonthIsOrdinary() {
        // April (0.98) is ordinary; May (0.99) too → nothing to say.
        assertNull(MarketSignalsEmailTemplates.seasonTip(LocalDate.of(2026, 3, 3), BG));
        // May ordinary, June +4%... still nothing; July only comes into view from May.
        assertTrue(MarketSignalsEmailTemplates.seasonTip(LocalDate.of(2026, 5, 3), BG).contains("юли"));
    }

    @Test
    void noCalendarNoTip() {
        assertNull(MarketSignalsEmailTemplates.seasonTip(LocalDate.of(2026, 6, 3), List.of()));
    }

    @Test
    void makesAreWrittenAsTheBrandsWriteThem() {
        assertTrue(EmailFormat.make("bmw").equals("BMW"));
        assertTrue(EmailFormat.make("mercedes-benz").equals("Mercedes-Benz"));
        assertTrue(EmailFormat.make("land rover").equals("Land Rover"));
        assertTrue(EmailFormat.make("Toyota").equals("Toyota"));
    }
}
