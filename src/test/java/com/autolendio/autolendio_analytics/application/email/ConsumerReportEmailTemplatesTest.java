package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerPriceBand;
import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerReportData;
import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerValuationCommand;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ConsumerReportEmailTemplatesTest {

    private final ConsumerReportEmailTemplates templates =
            new ConsumerReportEmailTemplates("", "https://autolensio.com");

    private static final ConsumerValuationCommand CAR = new ConsumerValuationCommand(
            "client@example.com", null,
            "BMW", "3 Series", "F30", "diesel", true, 2016, 180_000, null);

    private static final CarOfferFilterQuery SLICE_FILTER = CarOfferFilterQuery.builder()
            .make("BMW").model("3 Series").generation("F30")
            .minYear(2014).maxYear(2016)
            .build();

    private static ConfigStatsView stats(long sold, long active, String p25, String median, String p75,
                                         Integer dtsMedian, Confidence confidence) {
        return new ConfigStatsView(
                sold, active,
                dtsMedian, dtsMedian != null ? dtsMedian - 5 : null, dtsMedian != null ? dtsMedian + 10 : null,
                confidence,
                p25 != null ? new BigDecimal(p25) : null,
                median != null ? new BigDecimal(median) : null,
                p75 != null ? new BigDecimal(p75) : null,
                median != null ? new BigDecimal(median).add(BigDecimal.valueOf(500)) : null,
                null,
                confidence);
    }

    private static ConfigStatsView emptyStats() {
        return stats(0, 0, null, null, null, null, Confidence.RED);
    }

    private static ConsumerPriceBand band(String low, String mid, String high, ConsumerPriceBand.Source source) {
        return new ConsumerPriceBand(new BigDecimal(low), new BigDecimal(mid), new BigDecimal(high), source);
    }

    private static ConsumerReportData data(ConfigStatsView slice, ConfigStatsView model,
                                           ConsumerPriceBand band, ConsumerReportData.Scope scope) {
        return new ConsumerReportData(slice, model, band, scope, SLICE_FILTER);
    }

    private static ConsumerReportData solidReport() {
        return data(
                stats(20, 10, "11000", "12500", "14000", 25, Confidence.GREEN),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN),
                band("11000", "12500", "14000", ConsumerPriceBand.Source.SOLD),
                ConsumerReportData.Scope.SPEC);
    }

    @Test
    void buildsSubjectAndRecipientFromCommand() {
        EmailMessage msg = templates.sellValuationReport(CAR, solidReport());

        assertEquals("client@example.com", msg.to());
        assertEquals("Пазарна оценка на твоя BMW 3 Series", msg.subject());
    }

    @Test
    void rendersPriceBandAndDaysToSellFromSliceStats() {
        String body = templates.sellValuationReport(CAR, solidReport()).htmlBody();

        assertTrue(body.contains("Пазарна цена"));
        assertTrue(body.contains("12 500 €"));
        assertTrue(body.contains("11 000 €"));
        assertTrue(body.contains("14 000 €"));
        assertTrue(body.contains("<strong>25 дни</strong>"));
        assertTrue(body.contains("между 20 и 35 дни"));
        // sold-backed full-spec band: no scope note, no caution
        assertFalse(body.contains("на база всички"));
        assertFalse(body.contains("ориентировъчна"));
        assertTrue(body.contains("реално продадени"));
    }

    @Test
    void showsNoDataMessageWhenThereIsNoBand() {
        EmailMessage msg = templates.sellValuationReport(CAR,
                data(emptyStats(), emptyStats(), null, ConsumerReportData.Scope.GENERATION));

        String body = msg.htmlBody();
        assertTrue(body.contains("Няма достатъчно данни"));
        assertFalse(body.contains("Пазарна цена"));
        // no band -> the no-data box says everything; no scope note on top
        assertFalse(body.contains("на база всички"));
    }

    @Test
    void listingAnchoredBandExplainsItsBasisAndWarns() {
        ConsumerReportData report = data(
                stats(2, 6, "25000", "25000", "25000", null, Confidence.AMBER),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN),
                band("18400", "18400", "18400", ConsumerPriceBand.Source.LISTING_ANCHORED),
                ConsumerReportData.Scope.SPEC);

        String body = templates.sellValuationReport(CAR, report).htmlBody();
        assertTrue(body.contains("18 400 €"));
        assertTrue(body.contains("текущите обяви"));
        assertFalse(body.contains("реално продадени"));
        assertTrue(body.contains("ориентировъчна"));
    }

    @Test
    void thinSoldBandKeepsSoldExplainerButWarns() {
        ConsumerReportData report = data(
                stats(6, 0, "11000", "12500", "14000", 25, Confidence.AMBER),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN),
                band("11000", "12500", "14000", ConsumerPriceBand.Source.SOLD_THIN),
                ConsumerReportData.Scope.SPEC);

        String body = templates.sellValuationReport(CAR, report).htmlBody();
        assertTrue(body.contains("реално продадени"));
        assertTrue(body.contains("ориентировъчна"));
    }

    @Test
    void rendersPsRelaxedScopeNote() {
        ConsumerValuationCommand withPs = new ConsumerValuationCommand(
                "client@example.com", null,
                "BMW", "3 Series", "F30", "diesel", true, 2016, 180_000, 190);

        ConsumerReportData report = data(
                stats(20, 10, "11000", "12500", "14000", 25, Confidence.GREEN),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN),
                band("11000", "12500", "14000", ConsumerPriceBand.Source.SOLD),
                ConsumerReportData.Scope.PS_RELAXED);

        String body = templates.sellValuationReport(withPs, report).htmlBody();
        assertTrue(body.contains("всички мощностни варианти"));
        assertTrue(body.contains("190 к.с."));
    }

    @Test
    void rendersYearWidenedScopeNoteWithTheActualYearRange() {
        ConsumerReportData report = data(
                stats(20, 10, "11000", "12500", "14000", 25, Confidence.GREEN),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN),
                band("11000", "12500", "14000", ConsumerPriceBand.Source.SOLD),
                ConsumerReportData.Scope.YEAR_WIDENED);

        String body = templates.sellValuationReport(CAR, report).htmlBody();
        assertTrue(body.contains("близки години"));
        assertTrue(body.contains("2014–2016"));
    }

    @Test
    void rendersGenerationScopeNote() {
        ConsumerReportData report = data(
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN),
                band("9000", "12000", "15000", ConsumerPriceBand.Source.SOLD),
                ConsumerReportData.Scope.GENERATION);

        String body = templates.sellValuationReport(CAR, report).htmlBody();
        assertTrue(body.contains("12 000 €"));
        assertTrue(body.contains("на база всички"));
        assertTrue(body.contains("<strong>30 дни</strong>"));
    }

    @Test
    void marketContextCountsSoldInWindowAndActivesAsCurrent() {
        String body = templates.sellValuationReport(CAR, solidReport()).htmlBody();

        assertTrue(body.contains("80 продадени обяви през последните 90 дни и 40 активни обяви в момента."));
        assertFalse(body.contains("активни обяви през последните 90 дни"));
    }

    @Test
    void showsEnteredPowerInCarSummary() {
        ConsumerValuationCommand withPs = new ConsumerValuationCommand(
                "client@example.com", null,
                "BMW", "3 Series", "F30", "diesel", true, 2016, 180_000, 190);

        String body = templates.sellValuationReport(withPs, solidReport()).htmlBody();

        assertTrue(body.contains("190 к.с."));
    }

    @Test
    void escapesUserProvidedStringsInHtml() {
        ConsumerValuationCommand hostile = new ConsumerValuationCommand(
                "client@example.com", null,
                "<script>alert(1)</script>", "3\"Series", "F30", "diesel", null, 2016, null, null);

        String body = templates.sellValuationReport(hostile,
                data(emptyStats(), emptyStats(), null, ConsumerReportData.Scope.GENERATION)).htmlBody();
        assertFalse(body.contains("<script>"));
        assertTrue(body.contains("&lt;script&gt;"));
        assertTrue(body.contains("3&quot;Series"));
    }

    @Test
    void buyReportUsesBuyerFramingAndSubject() {
        EmailMessage msg = templates.buyValuationReport(CAR, solidReport());

        assertEquals("Реалната цена на BMW 3 Series", msg.subject());
        String body = msg.htmlBody();
        assertTrue(body.contains("Добра сделка"));
        assertTrue(body.contains("Реална пазарна цена"));
        assertTrue(body.contains("Над пазара"));
        assertTrue(body.contains("предимство в преговорите"));
        // seller labels must not leak into the buyer report
        assertFalse(body.contains("Бърза продажба"));
    }

    @Test
    void buyReportShowsAskingGapNegotiationHint() {
        // stats() leaves askingGapPct null, so build model stats with an explicit positive gap
        ConfigStatsView modelStats = new ConfigStatsView(
                80, 40, 30, 25, 40, Confidence.GREEN,
                new BigDecimal("9000"), new BigDecimal("12000"), new BigDecimal("15000"),
                new BigDecimal("13200"), 10, Confidence.GREEN);

        ConsumerReportData report = data(emptyStats(), modelStats, null, ConsumerReportData.Scope.GENERATION);

        String body = templates.buyValuationReport(CAR, report).htmlBody();
        assertTrue(body.contains("10% над"));

        // the sell report must not carry the negotiation hint
        String sellBody = templates.sellValuationReport(CAR, report).htmlBody();
        assertFalse(sellBody.contains("подлежи на преговори"));
    }

    @Test
    void rendersLogoImageWhenLogoUrlConfigured() {
        ConsumerReportEmailTemplates withLogo =
                new ConsumerReportEmailTemplates("https://autolensio.com/logo.png", "https://autolensio.com");

        String body = withLogo.sellValuationReport(CAR,
                data(emptyStats(), emptyStats(), null, ConsumerReportData.Scope.GENERATION)).htmlBody();
        assertTrue(body.contains("<img src=\"https://autolensio.com/logo.png\""));
        assertFalse(body.contains("<h1"));
    }

    @Test
    void rendersTextHeaderWhenNoLogoConfigured() {
        String body = templates.sellValuationReport(CAR,
                data(emptyStats(), emptyStats(), null, ConsumerReportData.Scope.GENERATION)).htmlBody();
        assertTrue(body.contains(">Autolensio</h1>"));
        assertFalse(body.contains("<img"));
    }
}
