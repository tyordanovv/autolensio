package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerPriceBand;
import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerReportData;
import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerValuationCommand;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Map;

/**
 * Builds the consumer market-report emails. Sellers and buyers get the same numbers
 * with intent-specific framing (a p75 price is "upper bound with patience" to a seller
 * and "above market" to a buyer). Unlike {@link EmailTemplates} the inputs here are raw
 * form values typed by anonymous visitors, so every dynamic string goes through
 * {@link #esc(String)} before it is placed into the HTML.
 * <p>
 * The service decides everything statistical ({@link ConsumerReportData}: which ladder
 * rung, which price band, from what source); this class only renders. Per email at most
 * one scope note (how far the search had to widen) and one caution note (band not backed
 * by a solid sold sample) appear, so low-data reports do not drown in disclaimers.
 */
@Component
public class ConsumerReportEmailTemplates {

    private static final Map<String, String> FUEL_LABELS = Map.of(
            "petrol", "Бензин",
            "diesel", "Дизел",
            "lpg", "Газ",
            "electric", "Електрическа",
            "hybrid", "Хибрид");

    /** Intent-specific wording slotted into the shared report layout. */
    private record ReportCopy(
            String title,
            String lowLabel,
            String midLabel,
            String highLabel,
            String priceExplainer,        // band built from recorded sales
            String listingPriceExplainer, // band anchored on discounted asking prices
            String dtsTitle,
            String dtsBody,          // format args: median days, optional range suffix
            boolean showAskingGap    // buyers get the asking-vs-sold negotiation hint
    ) {}

    private static final ReportCopy SELL_COPY = new ReportCopy(
            "Пазарна оценка на твоя автомобил",
            "Бърза продажба",
            "Пазарна цена",
            "Горна граница",
            """
            Цените са на база <strong>реално продадени</strong> автомобили през последните 90 дни, не обявени цени.
            Долната граница е ориентир за бърза продажба, горната — при повече търпение.
            """,
            """
            За тази конфигурация има малко реални продажби през последните 90 дни, затова оценката
            стъпва на цените на <strong>текущите обяви</strong>, намалени с типичната отстъпка при преговори.
            Долната граница е ориентир за бърза продажба, горната — при повече търпение.
            """,
            "Колко бързо се продава?",
            "Подобни автомобили намират купувач за около <strong>%d дни</strong>%s.",
            false);

    private static final ReportCopy BUY_COPY = new ReportCopy(
            "Пазарен доклад за автомобила, който гледаш",
            "Добра сделка",
            "Реална пазарна цена",
            "Над пазара",
            """
            Цените са на база <strong>реално продадени</strong> автомобили през последните 90 дни, не обявени цени.
            Цена под долната граница обикновено е изгодна сделка, а над горната — плащаш повече от пазара.
            """,
            """
            За тази конфигурация има малко реални продажби през последните 90 дни, затова оценката
            стъпва на цените на <strong>текущите обяви</strong>, намалени с типичната отстъпка при преговори.
            Цена под долната граница обикновено е изгодна сделка, а над горната — плащаш повече от пазара.
            """,
            "Колко бързо се продават?",
            "Подобни автомобили се продават за около <strong>%d дни</strong>%s. "
                    + "Обява, която стои на пазара значително по-дълго, ти дава предимство в преговорите.",
            true);

    private final String logoUrl;
    private final String siteUrl;

    public ConsumerReportEmailTemplates(
            @Value("${app.mail.logo-url:}") String logoUrl,
            @Value("${app.consumer-report.site-url:https://autolensio.com}") String siteUrl) {
        this.logoUrl = logoUrl;
        this.siteUrl = siteUrl;
    }

    public EmailMessage sellValuationReport(ConsumerValuationCommand car, ConsumerReportData data) {
        String subject = "Пазарна оценка на твоя %s %s".formatted(car.make(), car.model());
        return new EmailMessage(car.email(), subject, buildHtml(car, data, SELL_COPY));
    }

    public EmailMessage buyValuationReport(ConsumerValuationCommand car, ConsumerReportData data) {
        String subject = "Реалната цена на %s %s".formatted(car.make(), car.model());
        return new EmailMessage(car.email(), subject, buildHtml(car, data, BUY_COPY));
    }

    private String buildHtml(ConsumerValuationCommand car, ConsumerReportData data, ReportCopy copy) {
        ConfigStatsView slice = data.sliceStats();
        ConfigStatsView model = data.modelStats();
        Integer dtsMedian = slice.dtsMedian() != null ? slice.dtsMedian() : model.dtsMedian();
        Integer dtsP25 = slice.dtsMedian() != null ? slice.dtsP25() : model.dtsP25();
        Integer dtsP75 = slice.dtsMedian() != null ? slice.dtsP75() : model.dtsP75();

        return """
                <!DOCTYPE html>
                <html lang="bg">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                  <title>Пазарна оценка</title>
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
                              <h2 style="margin:0 0 8px;color:#111827;font-size:20px;font-weight:600;">%s</h2>
                """.formatted(copy.title())
                + carSummary(car)
                + priceSection(data.band(), copy)
                + scopeNote(data, car)
                + daysToSellSection(dtsMedian, dtsP25, dtsP75, copy)
                + marketContextSection(car, model, copy)
                + cautionNote(data.band())
                + ctaSection()
                + """
                            </td>
                          </tr>
                          <tr>
                            <td style="background-color:#f9fafb;padding:24px 40px;border-top:1px solid #e5e7eb;">
                              <p style="margin:0 0 8px;color:#9ca3af;font-size:12px;text-align:center;">
                                Получаваш този имейл, защото поиска безплатен пазарен доклад на Autolensio.
                              </p>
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

    private static String carSummary(ConsumerValuationCommand car) {
        StringBuilder details = new StringBuilder(car.year() + " г.");
        if (car.km() != null) {
            details.append(" &middot; ").append(formatNumber(car.km())).append(" км");
        }
        if (car.fuel() != null && !car.fuel().isBlank()) {
            details.append(" &middot; ").append(esc(fuelLabel(car.fuel())));
        }
        if (car.ps() != null) {
            details.append(" &middot; ").append(car.ps()).append(" к.с.");
        }
        if (Boolean.TRUE.equals(car.allWheelDrive())) {
            details.append(" &middot; 4x4");
        }
        return """
                <p style="margin:0 0 4px;color:#1a56db;font-size:17px;font-weight:700;">%s %s <span style="color:#6b7280;font-weight:400;">(%s)</span></p>
                <p style="margin:0 0 28px;color:#374151;font-size:14px;">%s</p>
                """.formatted(esc(car.make()), esc(car.model()), esc(car.generation()), details);
    }

    private static String priceSection(ConsumerPriceBand band, ReportCopy copy) {
        if (band == null) {
            return """
                    <table width="100%" cellpadding="0" cellspacing="0" style="background-color:#fef3c7;border-left:4px solid #f59e0b;border-radius:4px;margin-bottom:28px;">
                      <tr>
                        <td style="padding:16px 20px;color:#92400e;font-size:14px;line-height:1.5;">
                          <strong>Няма достатъчно данни за този модел, за да дадем надеждна оценка.</strong><br/>
                          Следим пазара непрекъснато — опитай отново след няколко седмици.
                        </td>
                      </tr>
                    </table>
                    """;
        }
        String explainer = band.source() == ConsumerPriceBand.Source.LISTING_ANCHORED
                ? copy.listingPriceExplainer()
                : copy.priceExplainer();
        return """
                <table width="100%%" cellpadding="0" cellspacing="0" style="margin-bottom:28px;">
                  <tr>
                    <td width="33%%" align="center" style="padding:16px 8px;background-color:#f9fafb;border-radius:8px 0 0 8px;border:1px solid #e5e7eb;border-right:0;">
                      <p style="margin:0 0 4px;color:#6b7280;font-size:12px;text-transform:uppercase;letter-spacing:0.5px;">%s</p>
                      <p style="margin:0;color:#111827;font-size:18px;font-weight:700;">%s</p>
                    </td>
                    <td width="34%%" align="center" style="padding:20px 8px;background-color:#eff6ff;border:2px solid #1a56db;border-radius:8px;">
                      <p style="margin:0 0 4px;color:#1a56db;font-size:12px;text-transform:uppercase;letter-spacing:0.5px;font-weight:700;">%s</p>
                      <p style="margin:0;color:#1a56db;font-size:24px;font-weight:700;">%s</p>
                    </td>
                    <td width="33%%" align="center" style="padding:16px 8px;background-color:#f9fafb;border-radius:0 8px 8px 0;border:1px solid #e5e7eb;border-left:0;">
                      <p style="margin:0 0 4px;color:#6b7280;font-size:12px;text-transform:uppercase;letter-spacing:0.5px;">%s</p>
                      <p style="margin:0;color:#111827;font-size:18px;font-weight:700;">%s</p>
                    </td>
                  </tr>
                </table>
                <p style="margin:0 0 28px;color:#6b7280;font-size:13px;line-height:1.6;">
                  %s
                </p>
                """.formatted(
                copy.lowLabel(), formatPrice(band.low()),
                copy.midLabel(), formatPrice(band.mid()),
                copy.highLabel(), formatPrice(band.high()),
                explainer);
    }

    /**
     * At most one note about how far the search had to widen. Skipped entirely when
     * there is no band — the no-data box already says everything.
     */
    private static String scopeNote(ConsumerReportData data, ConsumerValuationCommand car) {
        if (data.band() == null) {
            return "";
        }
        return switch (data.scope()) {
            case SPEC -> "";
            case PS_RELAXED -> note("""
                    За точно тази мощност (~%d к.с.) няма достатъчно скорошни данни, затова оценката
                    включва всички мощностни варианти на %s %s.
                    """.formatted(car.ps(), esc(car.make()), esc(car.model())));
            case YEAR_WIDENED -> note("""
                    За точно тази конфигурация има малко скорошни данни, затова оценката включва
                    близки години от същото поколение (%d–%d г.).
                    """.formatted(data.sliceFilter().getMinYear(), data.sliceFilter().getMaxYear()));
            case GENERATION -> note("""
                    За точно тази конфигурация има малко скорошни данни, затова оценката е на база всички
                    %s %s (%s).
                    """.formatted(esc(car.make()), esc(car.model()), esc(car.generation())));
        };
    }

    private static String note(String text) {
        return """
                <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:#eff6ff;border-left:4px solid #1a56db;border-radius:4px;margin-top:-16px;margin-bottom:24px;">
                  <tr>
                    <td style="padding:16px 20px;color:#1e40af;font-size:13px;line-height:1.6;">
                      %s
                    </td>
                  </tr>
                </table>
                """.formatted(text);
    }

    private static String daysToSellSection(Integer median, Integer p25, Integer p75, ReportCopy copy) {
        if (median == null) {
            return "";
        }
        String range = p25 != null && p75 != null
                ? " (обичайно между %d и %d дни)".formatted(p25, p75)
                : "";
        return """
                <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:#f0fdf4;border-left:4px solid #22c55e;border-radius:4px;margin-bottom:28px;">
                  <tr>
                    <td style="padding:16px 20px;color:#166534;font-size:14px;line-height:1.6;">
                      <strong>%s</strong><br/>
                      %s
                    </td>
                  </tr>
                </table>
                """.formatted(copy.dtsTitle(), copy.dtsBody().formatted(median, range));
    }

    private static String marketContextSection(ConsumerValuationCommand car, ConfigStatsView model, ReportCopy copy) {
        if (model.soldCount() == 0 && model.activeCount() == 0) {
            return "";
        }
        String asking = model.askingMedian() != null
                ? "<br/>Средна обявена цена на активните обяви: <strong>" + formatPrice(model.askingMedian()) + "</strong>."
                : "";
        String gap = "";
        if (copy.showAskingGap() && model.askingGapPct() != null && model.askingGapPct() > 0) {
            gap = "<br/>Продавачите обявяват средно <strong>%d%% над</strong> реалните продажни цени — обявената цена почти винаги подлежи на преговори."
                    .formatted(model.askingGapPct());
        }
        return """
                <p style="margin:0 0 28px;color:#374151;font-size:14px;line-height:1.7;">
                  <strong>Пазарът за %s %s (%s):</strong><br/>
                  %d продадени обяви през последните 90 дни и %d активни обяви в момента.%s%s
                </p>
                """.formatted(
                esc(car.make()), esc(car.model()), esc(car.generation()),
                model.soldCount(), model.activeCount(), asking, gap);
    }

    /** Amber caution whenever the band is not backed by a solid sold sample. */
    private static String cautionNote(ConsumerPriceBand band) {
        if (band == null || !band.lowCertainty()) {
            return "";
        }
        return """
                <table width="100%" cellpadding="0" cellspacing="0" style="background-color:#fef3c7;border-left:4px solid #f59e0b;border-radius:4px;margin-bottom:28px;">
                  <tr>
                    <td style="padding:16px 20px;color:#92400e;font-size:14px;line-height:1.5;">
                      Оценката е ориентировъчна — базирана е на ограничени пазарни данни за тази конфигурация.
                    </td>
                  </tr>
                </table>
                """;
    }

    private String ctaSection() {
        return """
                <table cellpadding="0" cellspacing="0" style="margin-bottom:8px;">
                  <tr>
                    <td style="border-radius:6px;background-color:#1a56db;">
                      <a href="%s" style="display:inline-block;padding:14px 28px;color:#ffffff;font-size:15px;font-weight:600;text-decoration:none;border-radius:6px;">
                        Виж повече на Autolensio
                      </a>
                    </td>
                  </tr>
                </table>
                """.formatted(esc(siteUrl));
    }

    private static String fuelLabel(String fuel) {
        return FUEL_LABELS.getOrDefault(fuel.toLowerCase(Locale.ROOT), fuel);
    }

    private static String formatPrice(BigDecimal price) {
        return formatNumber(price.longValue()) + " €";
    }

    private static String formatNumber(long value) {
        // European style with a no-break space (U+00A0) as thousands separator: 12 500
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
