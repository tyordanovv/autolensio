package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.dto.bestseller.FastestMoverStory;
import com.autolendio.autolendio_analytics.application.dto.bestseller.LongStayerStory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.YearMonth;
import java.util.Locale;
import java.util.Optional;

/**
 * Builds the monthly market-movers campaign HTML: a contrast-pairing story (the fastest-selling
 * generation this month vs. the generation with the most active listings stuck past the
 * stale-days threshold) rather than a ranked table. Same layout language as
 * {@link ConsumerReportEmailTemplates} (plain text-block HTML, {@link #esc(String)} on every
 * dynamic string). Unlike that class, there is no single recipient at render time — this produces
 * the {@link CampaignContent} that {@code BestSellerCampaignService} persists as a DRAFT, not an
 * {@code EmailMessage}.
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
    private final String frontendUrl;

    public BestSellerEmailTemplates(
            @Value("${app.mail.logo-url:}") String logoUrl,
            @Value("${app.frontend-url}") String frontendUrl) {
        this.logoUrl = logoUrl;
        this.frontendUrl = frontendUrl;
    }

    public CampaignContent render(String period, Optional<FastestMoverStory> fastest, Optional<LongStayerStory> stayer) {
        String monthLabel = monthLabel(period);
        String subject = subject(monthLabel, fastest, stayer);
        return new CampaignContent(subject, buildHtml(monthLabel, fastest, stayer));
    }

    private String buildHtml(String monthLabel, Optional<FastestMoverStory> fastest, Optional<LongStayerStory> stayer) {
        return """
                <!DOCTYPE html>
                <html lang="bg">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                  <title>Пазарни движения</title>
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
                              <h2 style="margin:0 0 24px;color:#111827;font-size:20px;font-weight:600;">Пазарни движения през %s</h2>
                """.formatted(esc(monthLabel))
                + storiesSection(fastest, stayer)
                + dashboardLink()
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

    private static String storiesSection(Optional<FastestMoverStory> fastest, Optional<LongStayerStory> stayer) {
        if (fastest.isEmpty() && stayer.isEmpty()) {
            return """
                    <p style="margin:0;color:#6b7280;font-size:14px;">Няма достатъчно данни за история този месец.</p>
                    """;
        }
        StringBuilder html = new StringBuilder();
        fastest.ifPresent(story -> html.append(fastestMoverStory(story)));
        stayer.ifPresent(story -> html.append(longStayerStory(story)));
        if (fastest.isPresent() && stayer.isPresent()) {
            html.append(bridgeLine(fastest.get(), stayer.get()));
        }
        return html.toString();
    }

    private static String fastestMoverStory(FastestMoverStory story) {
        String priceClause = story.priceMedian() != null
                ? ", при цена около " + formatPrice(story.priceMedian())
                : "";
        String narrative = """
                <p style="margin:0 0 12px;color:#111827;font-size:15px;line-height:1.6;">
                  <strong>%s %s%s</strong> върви като топъл хляб този месец — средно <strong>%d дни</strong> от обявяване до продажба%s.
                </p>
                """.formatted(
                esc(story.make()), esc(story.model()), generationSuffix(story.generation()),
                story.avgDaysToSell(), priceClause);

        String tip = "";
        if (story.nearMedianAvgDays() != null && story.aboveMedianAvgDays() != null
                && story.aboveMedianAvgDays() > story.nearMedianAvgDays()) {
            tip = tipBox("Ако имате " + esc(story.model()) + " в наличност, вижте на каква цена се продават последните — колите близо до "
                    + story.nearMedianAvgDays() + " дни, срещу " + story.aboveMedianAvgDays()
                    + " дни при по-скъпо обявените. Надценяването дори с малко го задържа по-дълго на пазара.");
        }
        return narrative + tip;
    }

    private static String longStayerStory(LongStayerStory story) {
        String priceGapClause = story.priceGapPct() != null && story.priceGapPct() > 0
                ? ", с около " + story.priceGapPct() + "% по-висока цена от подобните им обяви"
                : "";
        String narrative = """
                <p style="margin:0 0 12px;color:#111827;font-size:15px;line-height:1.6;">
                  Друга картина при <strong>%s %s%s</strong> — %d обяви стоят вече над <strong>%d дни</strong>%s.
                </p>
                """.formatted(
                esc(story.make()), esc(story.model()), generationSuffix(story.generation()),
                story.staleCount(), story.maxDaysListed(), priceGapClause);

        String tip = tipBox("Кола, която стои повече от 2–3 месеца без интерес, обикновено вика за нова цена.");
        return narrative + tip;
    }

    private static String bridgeLine(FastestMoverStory fastest, LongStayerStory stayer) {
        return """
                <p style="margin:20px 0 0;color:#374151;font-size:15px;font-weight:600;line-height:1.6;">
                  Разликата между %d и %d дни най-често е само цената.
                </p>
                """.formatted(fastest.avgDaysToSell(), stayer.maxDaysListed());
    }

    private static String tipBox(String text) {
        return """
                <table cellpadding="0" cellspacing="0" width="100%%" style="margin:0 0 20px;">
                  <tr>
                    <td style="background-color:#eff6ff;border-left:3px solid #1a56db;padding:12px 16px;border-radius:4px;">
                      <p style="margin:0;color:#1e3a8a;font-size:13px;line-height:1.5;"><strong>Съвет:</strong> %s</p>
                    </td>
                  </tr>
                </table>
                """.formatted(text);
    }

    private static String generationSuffix(String generation) {
        return generation == null || generation.isBlank() ? "" : " (" + esc(generation) + ")";
    }

    private String dashboardLink() {
        return """
                <p style="margin:8px 0 0;font-size:14px;">
                  <a href="%s/dashboard" style="color:#1a56db;text-decoration:none;font-weight:600;">Виж пълните данни в твоя dashboard &rarr;</a>
                </p>
                """.formatted(esc(frontendUrl));
    }

    private static String subject(String monthLabel, Optional<FastestMoverStory> fastest, Optional<LongStayerStory> stayer) {
        if (fastest.isPresent() && stayer.isPresent()) {
            return label(fastest.get()) + " се продава за " + fastest.get().avgDaysToSell() + " дни. "
                    + label(stayer.get()) + " чака вече " + monthsLabel(stayer.get().maxDaysListed());
        }
        if (fastest.isPresent()) {
            return label(fastest.get()) + " се продава само за " + fastest.get().avgDaysToSell() + " дни този месец";
        }
        if (stayer.isPresent()) {
            return label(stayer.get()) + " чака купувач вече " + monthsLabel(stayer.get().maxDaysListed());
        }
        return "Пазарни движения през " + monthLabel;
    }

    private static String label(FastestMoverStory story) {
        return story.make() + " " + story.model();
    }

    private static String label(LongStayerStory story) {
        return story.make() + " " + story.model();
    }

    private static String monthsLabel(int days) {
        int months = Math.max(1, Math.round(days / 30f));
        return months + (months == 1 ? " месец" : " месеца");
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
