package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.dto.bestseller.FastestMoverStory;
import com.autolendio.autolendio_analytics.application.dto.bestseller.LongStayerStory;
import com.autolendio.autolendio_analytics.application.email.BestSellerEmailTemplates.CampaignContent;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BestSellerEmailTemplatesTest {

    private static final String NBSP = "\u00A0";

    private final BestSellerEmailTemplates templates =
            new BestSellerEmailTemplates(EmailTestContext.ctx(), 90, "Тихомир");

    private static final FastestMoverStory FASTEST = FastestMoverStory.builder()
            .make("VW").model("Golf").generation("Mk7")
            .medianDaysToSell(9).soldCount(24).priceMedian(new BigDecimal("14200"))
            .nearMedianDays(7).aboveMedianDays(15)
            .build();

    private static final LongStayerStory STAYER = LongStayerStory.builder()
            .make("BMW").model("3 Series").generation("F30")
            .staleCount(47).activeCount(312).priceGapPct(14)
            .build();

    @Test
    void subjectNamesTheMonthNotAStatistic() {
        CampaignContent content = templates.render("2026-07", Optional.of(FASTEST), Optional.of(STAYER));

        assertEquals("Какво се продаде най-бързо през юли", content.subject());
    }

    @Test
    void longStayerIsStatedAsAShareOfLiveListings() {
        String html = templates.render("2026-07", Optional.of(FASTEST), Optional.of(STAYER)).html();

        assertTrue(html.contains("47 от 312 обяви (15%) стоят над 90" + NBSP + "дни"));
        assertTrue(html.contains("Застоялите са средно с 14% по-скъпи"));
        assertFalse(html.contains("Разликата между"), "the cross-model comparison line is gone");
    }

    @Test
    void fastestMoverQuotesTheMedianWithItsSampleSize() {
        String html = templates.render("2026-07", Optional.of(FASTEST), Optional.empty()).html();

        assertTrue(html.contains("обикновено <strong>9" + NBSP + "дни</strong>"));
        assertTrue(html.contains("14" + NBSP + "200" + NBSP + "€"));
        assertTrue(html.contains("по 24 продажби"));
        assertTrue(html.contains("тръгват за ~7" + NBSP + "дни, по-скъпите — за ~15" + NBSP + "дни"));
    }

    @Test
    void priceSplitOmittedWhenBucketsAreThin() {
        FastestMoverStory noSplit = FASTEST.toBuilder().nearMedianDays(null).aboveMedianDays(null).build();

        String html = templates.render("2026-07", Optional.of(noSplit), Optional.empty()).html();

        assertFalse(html.contains("по-скъпите"));
    }

    @Test
    void preheaderSummarisesBothStories() {
        String html = templates.render("2026-07", Optional.of(FASTEST), Optional.of(STAYER)).html();

        assertTrue(html.contains("Golf тръгва за 9" + NBSP + "дни. При 3 Series 15% от обявите стоят над 90" + NBSP + "дни."));
    }

    @Test
    void ctaGoesToTheGarageNotTheMissingDashboardRoute() {
        String html = templates.render("2026-07", Optional.of(FASTEST), Optional.empty()).html();

        assertFalse(html.contains("/dashboard\""));
        assertFalse(html.contains("/dashboard?"));
        assertTrue(html.contains("href=\"" + EmailTestContext.FRONTEND
                + "/garage?utm_source=email&amp;utm_medium=mkt&amp;utm_campaign=market_movers_2026-07&amp;utm_content=garage\""));
        assertTrue(html.contains("Вижте колите си"));
    }

    @Test
    void modelLinkEscapesPathSegments() {
        String html = templates.render("2026-07", Optional.empty(), Optional.empty()).html()
                + templates.render("2026-07", Optional.of(FASTEST.toBuilder().model("3 Series").build()), Optional.empty()).html();

        assertTrue(html.contains("/analytics/VW/3%20Series/Mk7?utm_source=email"));
    }

    @Test
    void keepsPersonalisationAndUnsubscribePlaceholdersForTheDispatcher() {
        String html = templates.render("2026-07", Optional.of(FASTEST), Optional.empty()).html();

        assertTrue(html.contains("{{firstName|колега}}"));
        assertTrue(html.contains("token=" + EmailBrand.UNSUBSCRIBE_TOKEN));
        assertTrue(html.contains("list=marketing"));
        assertTrue(html.contains("Поздрави,<br>Тихомир"));
    }

    @Test
    void escapesGenerationText() {
        FastestMoverStory malicious = FASTEST.toBuilder().generation("<script>alert(1)</script>").build();

        String html = templates.render("2026-01", Optional.of(malicious), Optional.empty()).html();

        assertFalse(html.contains("<script>alert(1)</script>"));
        assertTrue(html.contains("&lt;script&gt;"));
    }

    @Test
    void rendersFallbackWhenNeitherStoryQualifies() {
        String html = templates.render("2026-01", Optional.empty(), Optional.empty()).html();

        assertTrue(html.contains("няма модел с достатъчно продажби"));
    }

    @Test
    void stalePctRoundsAndSurvivesEmptyGenerations() {
        assertEquals(15, STAYER.stalePct());
        assertEquals(0, STAYER.toBuilder().activeCount(0).build().stalePct());
    }
}
