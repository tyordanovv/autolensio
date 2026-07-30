package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.dto.bestseller.BestSellerRow;
import com.autolendio.autolendio_analytics.application.email.BestSellerEmailTemplates.CampaignContent;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BestSellerEmailTemplatesTest {

    private final BestSellerEmailTemplates templates =
            new BestSellerEmailTemplates("", "https://autolensio.com");

    private static final List<BestSellerRow> ROWS = List.of(
            BestSellerRow.builder().make("VW").model("Golf").generation("Mk7")
                    .soldCount(24).priceMedian(new BigDecimal("12500")).build(),
            BestSellerRow.builder().make("BMW").model("3 Series").generation("F30")
                    .soldCount(18).priceMedian(null).build());

    @Test
    void subjectIncludesBulgarianMonthAndYear() {
        CampaignContent content = templates.render("2026-07", ROWS);

        assertEquals("Най-продавани автомобили през юли 2026", content.subject());
        assertTrue(content.html().contains("юли 2026"));
    }

    @Test
    void htmlListsEachRankedRowWithSoldCount() {
        String html = templates.render("2026-07", ROWS).html();

        assertTrue(html.contains("VW"));
        assertTrue(html.contains("Golf"));
        assertTrue(html.contains("Mk7"));
        assertTrue(html.contains("24 продадени"));
        assertTrue(html.contains("12 500 €"));

        assertTrue(html.contains("BMW"));
        assertTrue(html.contains("3 Series"));
        assertTrue(html.contains("18 продадени"));
    }

    @Test
    void escapesUserSuppliedGenerationText() {
        List<BestSellerRow> rows = List.of(BestSellerRow.builder()
                .make("VW").model("Golf").generation("<script>alert(1)</script>")
                .soldCount(9).build());

        String html = templates.render("2026-01", rows).html();

        assertFalse(html.contains("<script>alert(1)</script>"));
        assertTrue(html.contains("&lt;script&gt;"));
    }

    @Test
    void rendersFallbackMessageWhenNoRowsQualify() {
        String html = templates.render("2026-01", List.of()).html();

        assertTrue(html.contains("Няма достатъчно данни за класация този месец."));
    }

    @Test
    void usesLogoImageWhenLogoUrlConfigured() {
        BestSellerEmailTemplates withLogo =
                new BestSellerEmailTemplates("https://cdn.example.com/logo.png", "https://autolensio.com");

        String html = withLogo.render("2026-01", ROWS).html();

        assertTrue(html.contains("https://cdn.example.com/logo.png"));
    }
}
