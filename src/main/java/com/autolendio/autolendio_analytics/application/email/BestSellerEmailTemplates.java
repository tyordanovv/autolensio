package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.dto.bestseller.BestSellerRow;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

/**
 * Builds the monthly "best sellers" campaign HTML. Same layout language as
 * {@link ConsumerReportEmailTemplates} (plain text-block HTML, {@link #esc(String)} on every
 * dynamic string). Unlike that class, there is no single recipient at render time — this
 * produces the {@link CampaignContent} that {@code BestSellerCampaignService} persists as a
 * DRAFT, not an {@code EmailMessage}.
 */
@Component
public class BestSellerEmailTemplates {

    private static final String[] BG_MONTHS = {
            "януари", "февруари", "март", "април", "май", "юни",
            "юли", "август", "септември", "октомври", "ноември", "декември"
    };

    public record CampaignContent(String subject, String html) {
    }

    private final String logoUrl;
    private final String siteUrl;

    public BestSellerEmailTemplates(
            @Value("${app.mail.logo-url:}") String logoUrl,
            @Value("${app.consumer-report.site-url:https://autolensio.com}") String siteUrl) {
        this.logoUrl = logoUrl;
        this.siteUrl = siteUrl;
    }

    public CampaignContent render(String period, List<BestSellerRow> rows) {
        String monthLabel = monthLabel(period);
        String subject = "Най-продавани автомобили през " + monthLabel;
        return new CampaignContent(subject, buildHtml(monthLabel, rows));
    }

    private String buildHtml(String monthLabel, List<BestSellerRow> rows) {
        return """
                <!DOCTYPE html>
                <html lang="bg">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                  <title>Най-продавани автомобили</title>
                </head>
                <body style="margin:0;padding:0;background-color:#f4f6f8;font-family:Arial,sans-serif;">
                  <table width="100%" cellpadding="0" cellspacing="0" style="background-color:#f4f6f8;padding:40px 0;">
                    <tr>
                      <td align="center">
                        <table width="600" cellpadding="0" cellspacing="0" style="background-color:#ffffff;border-radius:8px;overflow:hidden;box-shadow:0 2px 8px rgba(0,0,0,0.08);">
                          <tr>
                            <td style="background-color:#1a56db;padding:32px 40px;">
                """
                + headerBrand()
                + """
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:40px;">
                              <h2 style="margin:0 0 8px;color:#111827;font-size:20px;font-weight:600;">Най-продавани автомобили през %s</h2>
                              <p style="margin:0 0 28px;color:#6b7280;font-size:14px;">Класация на база реално продадени автомобили през последните 30 дни.</p>
                """.formatted(esc(monthLabel))
                + rankingSection(rows)
                + ctaSection()
                + """
                            </td>
                          </tr>
                          <tr>
                            <td style="background-color:#f9fafb;padding:24px 40px;border-top:1px solid #e5e7eb;">
                              <p style="margin:0;color:#9ca3af;font-size:12px;text-align:center;">
                                &copy; 2026 Autolensio. Всички права запазени.
                              </p>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """;
    }

    private String headerBrand() {
        if (logoUrl == null || logoUrl.isBlank()) {
            return "<h1 style=\"margin:0;color:#ffffff;font-size:22px;font-weight:700;letter-spacing:-0.3px;\">Autolensio</h1>";
        }
        return "<img src=\"" + esc(logoUrl) + "\" alt=\"Autolensio\" height=\"36\" style=\"display:block;border:0;\"/>";
    }

    private static String rankingSection(List<BestSellerRow> rows) {
        if (rows.isEmpty()) {
            return """
                    <p style="margin:0 0 28px;color:#6b7280;font-size:14px;">Няма достатъчно данни за класация този месец.</p>
                    """;
        }
        StringBuilder rowsHtml = new StringBuilder();
        int rank = 1;
        for (BestSellerRow row : rows) {
            rowsHtml.append(rankRow(rank++, row));
        }
        return """
                <table width="100%%" cellpadding="0" cellspacing="0" style="margin-bottom:28px;border-collapse:collapse;">
                %s
                </table>
                """.formatted(rowsHtml);
    }

    private static String rankRow(int rank, BestSellerRow row) {
        String priceSuffix = row.priceMedian() != null
                ? " &middot; Медианна продажна цена: <strong>" + formatPrice(row.priceMedian()) + "</strong>"
                : "";
        return """
                <tr style="border-bottom:1px solid #e5e7eb;">
                  <td style="padding:16px 8px;width:40px;color:#1a56db;font-size:20px;font-weight:700;vertical-align:top;">%d</td>
                  <td style="padding:16px 8px;">
                    <p style="margin:0 0 4px;color:#111827;font-size:15px;font-weight:600;">%s %s <span style="color:#6b7280;font-weight:400;">(%s)</span></p>
                    <p style="margin:0;color:#6b7280;font-size:13px;">%d продадени през последния месец%s</p>
                  </td>
                </tr>
                """.formatted(
                rank,
                esc(row.make()), esc(row.model()), esc(row.generation()),
                row.soldCount(), priceSuffix);
    }

    private String ctaSection() {
        return """
                <table cellpadding="0" cellspacing="0" style="margin-bottom:8px;">
                  <tr>
                    <td style="border-radius:6px;background-color:#1a56db;">
                      <a href="%s" style="display:inline-block;padding:14px 28px;color:#ffffff;font-size:15px;font-weight:600;text-decoration:none;border-radius:6px;">
                        Разгледай пазара на Autolensio
                      </a>
                    </td>
                  </tr>
                </table>
                """.formatted(esc(siteUrl));
    }

    private static String monthLabel(String period) {
        YearMonth yearMonth = YearMonth.parse(period);
        return BG_MONTHS[yearMonth.getMonthValue() - 1] + " " + yearMonth.getYear();
    }

    private static String formatPrice(BigDecimal price) {
        return formatNumber(price.longValue()) + " €";
    }

    private static String formatNumber(long value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0", symbols).format(value);
    }

    private static String esc(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
