package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.dto.consumer.SellValuationCommand;
import com.autolendio.autolendio_analytics.domain.model.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Map;

/**
 * Builds the consumer market-report emails. Unlike {@link EmailTemplates} the inputs
 * here are raw form values typed by anonymous visitors, so every dynamic string goes
 * through {@link #esc(String)} before it is placed into the HTML.
 */
@Component
public class ConsumerReportEmailTemplates {

    private static final Map<String, String> FUEL_LABELS = Map.of(
            "petrol", "Бензин",
            "diesel", "Дизел",
            "lpg", "Газ",
            "electric", "Електрическа",
            "hybrid", "Хибрид");

    private final String logoUrl;
    private final String siteUrl;

    public ConsumerReportEmailTemplates(
            @Value("${app.mail.logo-url:}") String logoUrl,
            @Value("${app.consumer-report.site-url:https://autolensio.com}") String siteUrl) {
        this.logoUrl = logoUrl;
        this.siteUrl = siteUrl;
    }

    /**
     * @param specStats  stats for cars matching the user's spec (fuel/4x4, year and km windows)
     * @param modelStats whole-generation stats — market context and the fallback price source
     */
    public EmailMessage sellValuationReport(SellValuationCommand car,
                                            ConfigStatsView specStats,
                                            ConfigStatsView modelStats) {
        String subject = "Пазарна оценка на твоя %s %s".formatted(car.make(), car.model());
        return new EmailMessage(car.email(), subject, buildHtml(car, specStats, modelStats));
    }

    private String buildHtml(SellValuationCommand car, ConfigStatsView spec, ConfigStatsView model) {
        // Prefer the spec slice; if it has no sold-price signal, fall back to the whole generation.
        boolean usedFallback = spec.priceMedian() == null && model.priceMedian() != null;
        ConfigStatsView priceSource = usedFallback ? model : spec;
        Integer dtsMedian = spec.dtsMedian() != null ? spec.dtsMedian() : model.dtsMedian();
        Integer dtsP25 = spec.dtsMedian() != null ? spec.dtsP25() : model.dtsP25();
        Integer dtsP75 = spec.dtsMedian() != null ? spec.dtsP75() : model.dtsP75();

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
                              <h2 style="margin:0 0 8px;color:#111827;font-size:20px;font-weight:600;">Пазарна оценка на твоя автомобил</h2>
                """
                + carSummary(car)
                + priceSection(priceSource)
                + fallbackNote(usedFallback, car)
                + daysToSellSection(dtsMedian, dtsP25, dtsP75)
                + marketContextSection(car, model)
                + lowConfidenceNote(priceSource)
                + ctaSection()
                + """
                            </td>
                          </tr>
                          <tr>
                            <td style="background-color:#f9fafb;padding:24px 40px;border-top:1px solid #e5e7eb;">
                              <p style="margin:0 0 8px;color:#9ca3af;font-size:12px;text-align:center;">
                                Получаваш този имейл, защото поиска безплатна пазарна оценка на Autolensio.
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

    private static String carSummary(SellValuationCommand car) {
        StringBuilder details = new StringBuilder(car.year() + " г.");
        if (car.km() != null) {
            details.append(" &middot; ").append(formatNumber(car.km())).append(" км");
        }
        if (car.fuel() != null && !car.fuel().isBlank()) {
            details.append(" &middot; ").append(esc(fuelLabel(car.fuel())));
        }
        if (Boolean.TRUE.equals(car.allWheelDrive())) {
            details.append(" &middot; 4x4");
        }
        return """
                <p style="margin:0 0 4px;color:#1a56db;font-size:17px;font-weight:700;">%s %s <span style="color:#6b7280;font-weight:400;">(%s)</span></p>
                <p style="margin:0 0 28px;color:#374151;font-size:14px;">%s</p>
                """.formatted(esc(car.make()), esc(car.model()), esc(car.generation()), details);
    }

    private static String priceSection(ConfigStatsView stats) {
        if (stats.priceMedian() == null) {
            return """
                    <table width="100%" cellpadding="0" cellspacing="0" style="background-color:#fef3c7;border-left:4px solid #f59e0b;border-radius:4px;margin-bottom:28px;">
                      <tr>
                        <td style="padding:16px 20px;color:#92400e;font-size:14px;line-height:1.5;">
                          <strong>Няма достатъчно данни за продадени автомобили от този модел през последните 90 дни.</strong><br/>
                          Следим пазара непрекъснато — опитай отново след няколко седмици.
                        </td>
                      </tr>
                    </table>
                    """;
        }
        return """
                <table width="100%%" cellpadding="0" cellspacing="0" style="margin-bottom:28px;">
                  <tr>
                    <td width="33%%" align="center" style="padding:16px 8px;background-color:#f9fafb;border-radius:8px 0 0 8px;border:1px solid #e5e7eb;border-right:0;">
                      <p style="margin:0 0 4px;color:#6b7280;font-size:12px;text-transform:uppercase;letter-spacing:0.5px;">Бърза продажба</p>
                      <p style="margin:0;color:#111827;font-size:18px;font-weight:700;">%s</p>
                    </td>
                    <td width="34%%" align="center" style="padding:20px 8px;background-color:#eff6ff;border:2px solid #1a56db;border-radius:8px;">
                      <p style="margin:0 0 4px;color:#1a56db;font-size:12px;text-transform:uppercase;letter-spacing:0.5px;font-weight:700;">Пазарна цена</p>
                      <p style="margin:0;color:#1a56db;font-size:24px;font-weight:700;">%s</p>
                    </td>
                    <td width="33%%" align="center" style="padding:16px 8px;background-color:#f9fafb;border-radius:0 8px 8px 0;border:1px solid #e5e7eb;border-left:0;">
                      <p style="margin:0 0 4px;color:#6b7280;font-size:12px;text-transform:uppercase;letter-spacing:0.5px;">Горна граница</p>
                      <p style="margin:0;color:#111827;font-size:18px;font-weight:700;">%s</p>
                    </td>
                  </tr>
                </table>
                <p style="margin:0 0 28px;color:#6b7280;font-size:13px;line-height:1.6;">
                  Цените са на база <strong>реално продадени</strong> автомобили през последните 90 дни, не обявени цени.
                  Долната граница е ориентир за бърза продажба, горната — при повече търпение.
                </p>
                """.formatted(
                formatPrice(stats.priceP25()),
                formatPrice(stats.priceMedian()),
                formatPrice(stats.priceP75()));
    }

    private static String fallbackNote(boolean usedFallback, SellValuationCommand car) {
        if (!usedFallback) {
            return "";
        }
        return """
                <p style="margin:-16px 0 28px;color:#6b7280;font-size:13px;line-height:1.6;">
                  За точно твоята конфигурация има малко скорошни продажби, затова оценката е на база всички
                  %s %s (%s).
                </p>
                """.formatted(esc(car.make()), esc(car.model()), esc(car.generation()));
    }

    private static String daysToSellSection(Integer median, Integer p25, Integer p75) {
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
                      <strong>Колко бързо се продава?</strong><br/>
                      Подобни автомобили намират купувач за около <strong>%d дни</strong>%s.
                    </td>
                  </tr>
                </table>
                """.formatted(median, range);
    }

    private static String marketContextSection(SellValuationCommand car, ConfigStatsView model) {
        if (model.soldCount() == 0 && model.activeCount() == 0) {
            return "";
        }
        String asking = model.askingMedian() != null
                ? "<br/>Средна обявена цена на активните обяви: <strong>" + formatPrice(model.askingMedian()) + "</strong>."
                : "";
        return """
                <p style="margin:0 0 28px;color:#374151;font-size:14px;line-height:1.7;">
                  <strong>Пазарът за %s %s (%s):</strong><br/>
                  %d продадени и %d активни обяви през последните 90 дни.%s
                </p>
                """.formatted(
                esc(car.make()), esc(car.model()), esc(car.generation()),
                model.soldCount(), model.activeCount(), asking);
    }

    private static String lowConfidenceNote(ConfigStatsView priceSource) {
        if (priceSource.priceMedian() == null || priceSource.priceConfidence() != Confidence.RED) {
            return "";
        }
        return """
                <table width="100%" cellpadding="0" cellspacing="0" style="background-color:#fef3c7;border-left:4px solid #f59e0b;border-radius:4px;margin-bottom:28px;">
                  <tr>
                    <td style="padding:16px 20px;color:#92400e;font-size:14px;line-height:1.5;">
                      Оценката е ориентировъчна — базирана е на малък брой скорошни продажби.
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
        // European style with a no-break space as thousands separator: 12 500
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator(' ');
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
