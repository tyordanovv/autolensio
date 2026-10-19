package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.comparables.ComparableScope;
import com.autolendio.autolendio_analytics.application.dto.comparables.MarketPriceBand;
import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerReportData;
import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerValuationCommand;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsumerReportEmailTemplatesTest {

    private static final String NBSP = "\u00A0";

    private final ConsumerReportEmailTemplates templates = new ConsumerReportEmailTemplates(EmailTestContext.ctx());

    private static final ConsumerValuationCommand CAR = new ConsumerValuationCommand(
            "client@example.com", null,
            "BMW", "3 Series", "F30", "diesel", true, 2016, 180_000, null);

    private static final CarOfferFilterQuery SLICE_FILTER = CarOfferFilterQuery.builder()
            .make("BMW").model("3 Series").generation("F30")
            .minYear(2014).maxYear(2016)
            .build();

    private static ConfigStatsView stats(long sold, long active, String p25, String median, String p75,
                                         Integer dtsMedian, Confidence confidence) {
        return statsWithGap(sold, active, p25, median, p75, dtsMedian, confidence, null);
    }

    private static ConfigStatsView statsWithGap(long sold, long active, String p25, String median, String p75,
                                                Integer dtsMedian, Confidence confidence, Integer askingGapPct) {
        return new ConfigStatsView(
                sold, active,
                dtsMedian, dtsMedian != null ? dtsMedian - 5 : null, dtsMedian != null ? dtsMedian + 10 : null,
                confidence,
                p25 != null ? new BigDecimal(p25) : null,
                median != null ? new BigDecimal(median) : null,
                p75 != null ? new BigDecimal(p75) : null,
                median != null ? new BigDecimal(median).add(BigDecimal.valueOf(500)) : null,
                askingGapPct,
                confidence, null, 90);
    }

    private static ConfigStatsView emptyStats() {
        return stats(0, 0, null, null, null, null, Confidence.RED);
    }

    private static MarketPriceBand band(String low, String mid, String high, MarketPriceBand.Source source) {
        return new MarketPriceBand(new BigDecimal(low), new BigDecimal(mid), new BigDecimal(high), source);
    }

    private static ConsumerReportData data(ConfigStatsView slice, ConfigStatsView model,
                                           MarketPriceBand band, ComparableScope scope) {
        return new ConsumerReportData(slice, model, band, scope, SLICE_FILTER);
    }

    private static ConsumerReportData solidReport() {
        return data(
                stats(20, 10, "11000", "12500", "14000", 25, Confidence.GREEN),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN),
                band("11000", "12500", "14000", MarketPriceBand.Source.SOLD),
                ComparableScope.SPEC);
    }

    private static String eur(String grouped) {
        return grouped.replace(" ", NBSP) + NBSP + "€";
    }

    @Test
    void sellSubjectLeadsWithTheNumber() {
        EmailMessage msg = templates.sellValuationReport(CAR, solidReport());

        assertEquals("client@example.com", msg.to());
        assertEquals("Твоят BMW 3 Series: около " + eur("12 500"), msg.subject());
        assertEquals(EmailCategory.CONSUMER, msg.category());
    }

    @Test
    void rendersHeroPriceRangeAndDaysToSellWithNoBreakSpaces() {
        String body = templates.sellValuationReport(CAR, solidReport()).htmlBody();

        assertTrue(body.contains("Пазарна цена"));
        assertTrue(body.contains(eur("12 500")));
        assertTrue(body.contains(eur("11 000")));
        assertTrue(body.contains(eur("14 000")));
        assertTrue(body.contains("Продава се обикновено за ~25" + NBSP + "дни (между 20 и 35)"));
        assertTrue(body.contains("Коли като твоята се продават за ~25" + NBSP + "дни."), "preheader");
        assertFalse(body.contains("12 500 €"), "no plain-space separators left");
    }

    @Test
    void solidBandHasOneMethodBlockAndNoUncertaintyMarkers() {
        String body = templates.sellValuationReport(CAR, solidReport()).htmlBody();

        assertTrue(body.contains("Как изчислихме"));
        assertTrue(body.contains("По реално продадени коли като твоята за последните 3 месеца"));
        assertTrue(body.contains("На база 20 продажби и 10 обяви."));
        assertFalse(body.contains("ориентировъчно"));
        assertFalse(body.contains("●"));
    }

    @Test
    void lowCertaintyBandIsRoundedAndMarkedAtTheNumber() {
        ConsumerReportData report = data(
                stats(2, 6, "21000", "22950", "25000", null, Confidence.AMBER),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN),
                band("20700", "22950", "25100", MarketPriceBand.Source.LISTING_ANCHORED),
                ComparableScope.SPEC);

        EmailMessage msg = templates.sellValuationReport(CAR, report);
        String body = msg.htmlBody();

        assertTrue(body.contains("~" + eur("23 000")));
        assertFalse(body.contains("22" + NBSP + "950"));
        assertTrue(body.contains("ориентировъчно"));
        assertTrue(body.contains("●"));
        assertTrue(body.contains("тръгнахме от обявите в момента"));
        assertEquals("Твоят BMW 3 Series: около " + eur("23 000"), msg.subject());
    }

    @Test
    void thinSoldBandSaysSoIncomparablyFewSales() {
        ConsumerReportData report = data(
                stats(6, 0, "11000", "12500", "14000", 25, Confidence.AMBER),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN),
                band("11000", "12500", "14000", MarketPriceBand.Source.SOLD_THIN),
                ComparableScope.SPEC);

        String body = templates.sellValuationReport(CAR, report).htmlBody();
        assertTrue(body.contains("но са малко на брой"));
        assertTrue(body.contains("ориентировъчно"));
    }

    @Test
    void noBandMeansAnHonestNoDataEmail() {
        EmailMessage msg = templates.sellValuationReport(CAR,
                data(emptyStats(), emptyStats(), null, ComparableScope.GENERATION));

        assertEquals("BMW 3 Series: още нямаме достатъчно данни", msg.subject());
        assertTrue(msg.htmlBody().contains("Предпочитаме да не гадаем"));
        assertFalse(msg.htmlBody().contains("Пазарна цена"));
        assertFalse(msg.htmlBody().contains("Как изчислихме"));
        assertTrue(msg.htmlBody().contains(EmailTestContext.SITE + "/prodavam?utm_source=email"));
    }

    @Test
    void scopeNotesLiveInsideTheMethodBlock() {
        ConsumerValuationCommand withPs = new ConsumerValuationCommand(
                "client@example.com", null, "BMW", "3 Series", "F30", "diesel", true, 2016, 180_000, 190);
        ConfigStatsView slice = stats(20, 10, "11000", "12500", "14000", 25, Confidence.GREEN);
        ConfigStatsView model = stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN);
        MarketPriceBand sold = band("11000", "12500", "14000", MarketPriceBand.Source.SOLD);

        assertTrue(templates.sellValuationReport(withPs, data(slice, model, sold, ComparableScope.PS_RELAXED))
                .htmlBody().contains("Включихме всички мощности на 3 Series"));
        assertTrue(templates.sellValuationReport(CAR, data(slice, model, sold, ComparableScope.YEAR_WIDENED))
                .htmlBody().contains("Включихме и коли от 2014–2016" + NBSP + "г."));
        assertTrue(templates.sellValuationReport(CAR, data(slice, model, sold, ComparableScope.GENERATION))
                .htmlBody().contains("Сравнихме с всички BMW 3 Series (F30)."));
    }

    @Test
    void daysToSellFallsBackToGenerationWhenSliceIsRed() {
        ConsumerReportData report = data(
                stats(3, 10, "11000", "12500", "14000", null, Confidence.RED),
                stats(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN),
                band("11000", "12500", "14000", MarketPriceBand.Source.SOLD),
                ComparableScope.SPEC);

        assertTrue(templates.sellValuationReport(CAR, report).htmlBody().contains("~30" + NBSP + "дни"));
    }

    @Test
    void sellCtaPointsAtTheBuyFormWithDealerCrossSell() {
        String body = templates.sellValuationReport(CAR, solidReport()).htmlBody();

        assertTrue(body.contains(EmailTestContext.SITE
                + "/kupuvam?utm_source=email&amp;utm_medium=consumer&amp;utm_campaign=consumer_report_sell&amp;utm_content=solid"));
        assertTrue(body.contains(EmailTestContext.SITE + "/za-avtokashti?"));
        assertFalse(body.contains("Виж повече на Autolensio"));
    }

    @Test
    void showsEnteredDetailsInCarSummary() {
        ConsumerValuationCommand withPs = new ConsumerValuationCommand(
                "client@example.com", null, "BMW", "3 Series", "F30", "diesel", true, 2016, 180_000, 190);

        String body = templates.sellValuationReport(withPs, solidReport()).htmlBody();

        assertTrue(body.contains("2016" + NBSP + "г. · 180" + NBSP + "000" + NBSP + "км · Дизел · 190" + NBSP + "к.с. · 4x4"));
    }

    @Test
    void escapesUserProvidedStringsInHtml() {
        ConsumerValuationCommand hostile = new ConsumerValuationCommand(
                "client@example.com", null,
                "<script>alert(1)</script>", "3\"Series", "F30", "diesel", null, 2016, null, null);

        String body = templates.sellValuationReport(hostile,
                data(emptyStats(), emptyStats(), null, ComparableScope.GENERATION)).htmlBody();
        assertFalse(body.contains("<script>"));
        assertTrue(body.contains("&lt;script&gt;"));
        assertTrue(body.contains("3&quot;Series"));
    }

    @Test
    void buyReportUsesBuyerFramingAndNegotiationHint() {
        ConsumerReportData report = data(
                stats(20, 10, "11000", "12500", "14000", 25, Confidence.GREEN),
                statsWithGap(80, 40, "9000", "12000", "15000", 30, Confidence.GREEN, 10),
                band("11000", "12500", "14000", MarketPriceBand.Source.SOLD),
                ComparableScope.SPEC);

        EmailMessage msg = templates.buyValuationReport(CAR, report);
        String body = msg.htmlBody();

        assertEquals("BMW 3 Series: реалната цена е ~" + eur("12 500"), msg.subject());
        assertTrue(body.contains("Справедлива цена"));
        assertTrue(body.contains("Изгодна сделка под"));
        assertTrue(body.contains("Надплащаш над"));
        assertTrue(body.contains("средно с 10% над цената, на която реално продават"));
        assertTrue(body.contains("питай смело"));
        assertFalse(body.contains("Бърза продажба"));

        String sellBody = templates.sellValuationReport(CAR, report).htmlBody();
        assertFalse(sellBody.contains("пазарлъкът е нормален"), "the sell report has no negotiation hint");
    }

    @Test
    void methodBlockCarriesTheAsOfDate() {
        EmailMessage msg = templates.build(CAR, solidReport(), ConsumerReportEmailTemplates.Intent.SELL,
                Instant.parse("2026-10-17T10:00:00Z"));

        assertTrue(msg.htmlBody().contains("Към 17.10.2026" + NBSP + "г."));
    }

    @Test
    void usesLogoImageWhenConfiguredWithWordmarkAsText() {
        String body = new ConsumerReportEmailTemplates(EmailTestContext.withLogo("https://autolensio.com/logo.png"))
                .sellValuationReport(CAR, solidReport()).htmlBody();

        assertTrue(body.contains("<img src=\"https://autolensio.com/logo.png\""));
        assertTrue(body.contains("alt=\"\""), "the mark is decoration; the wordmark is live text");
        assertTrue(body.contains(">Autolensio</td>"));
    }
}
