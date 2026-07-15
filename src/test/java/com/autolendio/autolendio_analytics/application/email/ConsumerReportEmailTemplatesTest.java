package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerValuationCommand;
import com.autolendio.autolendio_analytics.domain.model.EmailMessage;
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

    @Test
    void buildsSubjectAndRecipientFromCommand() {
        EmailMessage msg = templates.sellValuationReport(CAR,
                stats(20, 10, "11000", "12500", "14000", 25, Confidence.GREEN),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN));

        assertEquals("client@example.com", msg.to());
        assertEquals("Пазарна оценка на твоя BMW 3 Series", msg.subject());
    }

    @Test
    void rendersPriceRangesAndDaysToSellFromSpecStats() {
        EmailMessage msg = templates.sellValuationReport(CAR,
                stats(20, 10, "11000", "12500", "14000", 25, Confidence.GREEN),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN));

        String body = msg.htmlBody();
        assertTrue(body.contains("Пазарна цена"));
        assertTrue(body.contains("12 500 €"));
        assertTrue(body.contains("11 000 €"));
        assertTrue(body.contains("14 000 €"));
        assertTrue(body.contains("<strong>25 дни</strong>"));
        assertTrue(body.contains("между 20 и 35 дни"));
        // spec slice had data — no fallback note
        assertFalse(body.contains("на база всички"));
    }

    @Test
    void fallsBackToGenerationStatsWhenSpecSliceHasNoPrices() {
        EmailMessage msg = templates.sellValuationReport(CAR,
                emptyStats(),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN));

        String body = msg.htmlBody();
        assertTrue(body.contains("12 000 €"));
        assertTrue(body.contains("на база всички"));
        assertTrue(body.contains("<strong>30 дни</strong>"));
    }

    @Test
    void showsNoDataMessageWhenNothingSoldAnywhere() {
        EmailMessage msg = templates.sellValuationReport(CAR, emptyStats(), emptyStats());

        String body = msg.htmlBody();
        assertTrue(body.contains("Няма достатъчно данни"));
        assertFalse(body.contains("Пазарна цена"));
    }

    @Test
    void warnsWhenEstimateIsBasedOnFewSales() {
        EmailMessage msg = templates.sellValuationReport(CAR,
                stats(3, 1, "11000", "12500", "14000", null, Confidence.RED),
                stats(3, 1, "11000", "12500", "14000", null, Confidence.RED));

        assertTrue(msg.htmlBody().contains("ориентировъчна"));
    }

    @Test
    void showsEnteredPowerInCarSummary() {
        ConsumerValuationCommand withPs = new ConsumerValuationCommand(
                "client@example.com", null,
                "BMW", "3 Series", "F30", "diesel", true, 2016, 180_000, 190);

        String body = templates.sellValuationReport(withPs,
                stats(20, 10, "11000", "12500", "14000", 25, Confidence.GREEN),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN)).htmlBody();

        assertTrue(body.contains("190 к.с."));
    }

    @Test
    void rendersPsRelaxedNoteWhenPsBandWasDropped() {
        ConsumerValuationCommand withPs = new ConsumerValuationCommand(
                "client@example.com", null,
                "BMW", "3 Series", "F30", "diesel", true, 2016, 180_000, 190);

        String body = templates.sellValuationReport(withPs,
                stats(20, 10, "11000", "12500", "14000", 25, Confidence.GREEN),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN),
                true).htmlBody();

        assertTrue(body.contains("всички мощностни варианти"));
        assertTrue(body.contains("190 к.с."));
    }

    @Test
    void omitsPsRelaxedNoteWhenPsBandWasHonoured() {
        String body = templates.sellValuationReport(CAR,
                stats(20, 10, "11000", "12500", "14000", 25, Confidence.GREEN),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN),
                false).htmlBody();

        assertFalse(body.contains("всички мощностни варианти"));
    }

    @Test
    void escapesUserProvidedStringsInHtml() {
        ConsumerValuationCommand hostile = new ConsumerValuationCommand(
                "client@example.com", null,
                "<script>alert(1)</script>", "3\"Series", "F30", "diesel", null, 2016, null, null);

        String body = templates.sellValuationReport(hostile, emptyStats(), emptyStats()).htmlBody();
        assertFalse(body.contains("<script>"));
        assertTrue(body.contains("&lt;script&gt;"));
        assertTrue(body.contains("3&quot;Series"));
    }

    @Test
    void buyReportUsesBuyerFramingAndSubject() {
        EmailMessage msg = templates.buyValuationReport(CAR,
                stats(20, 10, "11000", "12500", "14000", 25, Confidence.GREEN),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN));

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

        String body = templates.buyValuationReport(CAR, emptyStats(), modelStats).htmlBody();
        assertTrue(body.contains("10% над"));

        // the sell report must not carry the negotiation hint
        String sellBody = templates.sellValuationReport(CAR, emptyStats(), modelStats).htmlBody();
        assertFalse(sellBody.contains("подлежи на преговори"));
    }

    @Test
    void rendersLogoImageWhenLogoUrlConfigured() {
        ConsumerReportEmailTemplates withLogo =
                new ConsumerReportEmailTemplates("https://autolensio.com/logo.png", "https://autolensio.com");

        String body = withLogo.sellValuationReport(CAR, emptyStats(), emptyStats()).htmlBody();
        assertTrue(body.contains("<img src=\"https://autolensio.com/logo.png\""));
        assertFalse(body.contains("<h1"));
    }

    @Test
    void rendersTextHeaderWhenNoLogoConfigured() {
        String body = templates.sellValuationReport(CAR, emptyStats(), emptyStats()).htmlBody();
        assertTrue(body.contains(">Autolensio</h1>"));
        assertFalse(body.contains("<img"));
    }
}
