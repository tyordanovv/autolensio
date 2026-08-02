package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.dto.bestseller.FastestMoverStory;
import com.autolendio.autolendio_analytics.application.dto.bestseller.LongStayerStory;
import com.autolendio.autolendio_analytics.application.email.BestSellerEmailTemplates.CampaignContent;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class BestSellerEmailTemplatesTest {

    private final BestSellerEmailTemplates templates =
            new BestSellerEmailTemplates("", "https://dashboard.autolensio.com");

    private static final FastestMoverStory FASTEST = FastestMoverStory.builder()
            .make("VW").model("Golf").generation("Mk7")
            .avgDaysToSell(9).soldCount(24).priceMedian(new BigDecimal("14200"))
            .nearMedianAvgDays(7).aboveMedianAvgDays(15)
            .build();

    private static final LongStayerStory STAYER = LongStayerStory.builder()
            .make("BMW").model("3 Series").generation("F30")
            .staleCount(3).maxDaysListed(120).priceGapPct(10)
            .build();

    @Test
    void subjectTellsBothStoriesWhenBothPresent() {
        CampaignContent content = templates.render("2026-07", Optional.of(FASTEST), Optional.of(STAYER));

        assertEquals("VW Golf се продава за 9 дни. BMW 3 Series чака вече 4 месеца", content.subject());
    }

    @Test
    void htmlIncludesBothNarrativesAndBridgeLine() {
        String html = templates.render("2026-07", Optional.of(FASTEST), Optional.of(STAYER)).html();

        assertTrue(html.contains("юли 2026"));
        assertTrue(html.contains("VW"));
        assertTrue(html.contains("Golf"));
        assertTrue(html.contains("Mk7"));
        assertTrue(html.contains("14 200 €"));
        assertTrue(html.contains("BMW"));
        assertTrue(html.contains("3 Series"));
        assertTrue(html.contains("F30"));
        assertTrue(html.contains("120 дни"));
        assertTrue(html.contains("Разликата между 9 и 120 дни най-често е само цената."));
    }

    @Test
    void tipOmittedWhenPriceSplitHasTooFewSamples() {
        FastestMoverStory noSplit = FASTEST.toBuilder().nearMedianAvgDays(null).aboveMedianAvgDays(null).build();

        String html = templates.render("2026-07", Optional.of(noSplit), Optional.empty()).html();

        assertFalse(html.contains("Съвет:"));
    }

    @Test
    void fastestOnlyRendersSingleStoryWithoutBridgeLine() {
        CampaignContent content = templates.render("2026-07", Optional.of(FASTEST), Optional.empty());

        assertEquals("VW Golf се продава само за 9 дни този месец", content.subject());
        assertFalse(content.html().contains("Разликата между"));
        assertFalse(content.html().contains("BMW"));
    }

    @Test
    void stayerOnlyRendersSingleStoryWithoutBridgeLine() {
        CampaignContent content = templates.render("2026-07", Optional.empty(), Optional.of(STAYER));

        assertEquals("BMW 3 Series чака купувач вече 4 месеца", content.subject());
        assertFalse(content.html().contains("Разликата между"));
        assertFalse(content.html().contains("Golf"));
    }

    @Test
    void escapesUserSuppliedGenerationText() {
        FastestMoverStory malicious = FASTEST.toBuilder().generation("<script>alert(1)</script>").build();

        String html = templates.render("2026-01", Optional.of(malicious), Optional.empty()).html();

        assertFalse(html.contains("<script>alert(1)</script>"));
        assertTrue(html.contains("&lt;script&gt;"));
    }

    @Test
    void rendersFallbackMessageWhenNeitherStoryQualifies() {
        String html = templates.render("2026-01", Optional.empty(), Optional.empty()).html();

        assertTrue(html.contains("Няма достатъчно данни за история този месец."));
    }

    @Test
    void hasNoCtaButtonAndLinksToDashboardInstead() {
        String html = templates.render("2026-01", Optional.of(FASTEST), Optional.empty()).html();

        assertFalse(html.contains("Разгледай пазара"));
        assertTrue(html.contains("href=\"https://dashboard.autolensio.com/dashboard\""));
    }

    @Test
    void usesLogoImageWhenLogoUrlConfigured() {
        BestSellerEmailTemplates withLogo =
                new BestSellerEmailTemplates("https://cdn.example.com/logo.png", "https://dashboard.autolensio.com");

        String html = withLogo.render("2026-01", Optional.of(FASTEST), Optional.empty()).html();

        assertTrue(html.contains("https://cdn.example.com/logo.png"));
    }
}
