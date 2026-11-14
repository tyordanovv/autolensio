package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;

import java.time.Year;
import java.util.List;

/**
 * The one visual language every outbound email is built from: the page shell, the header and
 * footer bookends, and the content components.
 *
 * <p>Rules this class exists to enforce, each learned from a rendering bug:
 * <ul>
 *   <li><b>Fluid, not fixed.</b> The card is {@code width:100%; max-width:600px} with a ghost
 *       table for Outlook. The old fixed {@code width="600"} table was cut off or shrunk to ~62%
 *       on every phone, which hid the price band of the consumer report.</li>
 *   <li><b>Dark mode is explicit.</b> Every element that sets an inline background or colour
 *       also carries its token class ({@code tile}, {@code t-ink}, …) so the
 *       {@code prefers-color-scheme} block can repaint it; an element without one stays light
 *       inside a dark card.</li>
 *   <li><b>One preheader per email.</b> Without it the inbox preview showed "Autolensio"
 *       followed by a heading that repeated the subject.</li>
 *   <li><b>Accessible defaults.</b> Layout tables are {@code role="presentation"}, the logo is
 *       decoration ({@code alt=""}) next to a live-text wordmark, and the button colour is
 *       {@link #BLUE}, the brand blue (6.0:1 against white, so it passes AA).</li>
 *   <li><b>Numbers only through {@link EmailFormat}.</b></li>
 * </ul>
 *
 * <p>Footers of SERVICE and MARKETING mail link to the preferences page with the literal
 * placeholder {@value #UNSUBSCRIBE_TOKEN}; whoever sends the email substitutes the recipient's
 * token, since templates are rendered before (and, for campaigns, independently of) the recipient.
 */
public final class EmailBrand {

    /** Replaced with the recipient's {@code users.unsubscribe_token} at send time. */
    public static final String UNSUBSCRIBE_TOKEN = "{{unsubscribeToken}}";

    static final String FONT = "-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif";

    static final String PAGE = "#F1F5F9";
    static final String CARD = "#FFFFFF";
    static final String TILE = "#F8FAFC";
    static final String BORDER = "#E2E8F0";
    static final String INK = "#0F172A";
    static final String BODY = "#334155";
    static final String MUTED = "#64748B";
    /** Header/footer bookend — the logo's own background, so the mark sits with no visible edge. */
    static final String NAVY = "#0E1A32";
    /** The brand blue of the logo and both sites: header accent bar, button, links, progress. */
    static final String BLUE = "#0C56E9";
    static final String BTN = BLUE;
    static final String LINK = BLUE;
    static final String AMBER_TEXT = "#92400E";
    static final String AMBER_BG = "#FFFBEB";
    static final String AMBER_BORDER = "#FDE68A";
    static final String TEAL_TEXT = "#0F6E60";
    static final String TEAL_BG = "#ECFBF8";
    static final String TEAL_BORDER = "#8FE0D1";
    static final String FOOT_TEXT = "#CBD5E1";
    static final String FOOT_MUTED = "#94A3B8";

    private EmailBrand() {
    }

    // ---------------------------------------------------------------- page

    /** A complete branded email: shell, header, the given body blocks, and the footer. */
    static String page(EmailContext ctx, String title, String preheader, String body, Footer footer) {
        return documentOpen(title, preheader)
                + header(ctx.logoUrl())
                + "<tr><td class=\"px bg-card\" style=\"background:" + CARD + ";padding:28px 32px 8px;font-family:"
                + FONT + ";\">\n" + body + "\n</td></tr>\n"
                + footer(ctx, footer)
                + documentClose();
    }

    /**
     * A note that should read like a person wrote it: no card, no masthead, no button. Still
     * multipart, still carries the legal line and the unsubscribe link — "personal" is a tone,
     * not an exemption from the rules.
     */
    static String personalPage(EmailContext ctx, String preheader, String body, Footer footer) {
        String unsubscribe = footer.hasPreferences()
                ? " · <a href=\"" + unsubscribeUrl(ctx, footer) + "\" style=\"color:#777777;\">"
                        + esc(footer.unsubscribeLabel()) + "</a>"
                : "";
        return """
                <!DOCTYPE html>
                <html lang="bg">
                <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="color-scheme" content="light dark">
                <meta name="supported-color-schemes" content="light dark">
                <title>Autolensio</title>
                <style>@media (prefers-color-scheme:dark){body,.wrap{background:#111111!important}.t-body{color:#E5E5E5!important}.t-muted{color:#9A9A9A!important}}</style>
                </head>
                <body style="margin:0;padding:0;background:#FFFFFF;">
                %s
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" class="wrap" style="background:#FFFFFF;"><tr><td style="padding:20px 16px;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" style="max-width:560px;"><tr><td style="font-family:%s;">
                %s
                <p class="t-muted" style="margin:24px 0 0;font-size:12px;line-height:18px;color:#777777;">%s · &copy; %d%s</p>
                </td></tr></table></td></tr></table>
                </body>
                </html>
                """.formatted(preheaderDiv(preheader, "#FFFFFF"), FONT, body, esc(ctx.legalLine()),
                Year.now().getValue(), unsubscribe);
    }

    /** A paragraph in the plain look of {@link #personalPage}. */
    static String personalParagraph(String html) {
        return "<p class=\"t-body\" style=\"margin:0 0 16px;font-size:16px;line-height:24px;color:#222222;\">"
                + html + "</p>\n";
    }

    private static String documentOpen(String title, String preheader) {
        return """
                <!DOCTYPE html>
                <html lang="bg" xmlns:v="urn:schemas-microsoft-com:vml" xmlns:o="urn:schemas-microsoft-com:office:office">
                <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="x-apple-disable-message-reformatting">
                <meta name="format-detection" content="telephone=no, date=no, address=no, email=no, url=no">
                <meta name="color-scheme" content="light dark">
                <meta name="supported-color-schemes" content="light dark">
                <title>%s</title>
                <!--[if mso]><noscript><xml><o:OfficeDocumentSettings><o:PixelsPerInch>96</o:PixelsPerInch></o:OfficeDocumentSettings></xml></noscript>
                <style>table,td,p,a,h1{font-family:Arial,sans-serif!important}</style><![endif]-->
                <style>
                  body{margin:0!important;padding:0!important;width:100%%!important;-webkit-text-size-adjust:100%%;-ms-text-size-adjust:100%%}
                  table{border-collapse:separate;mso-table-lspace:0;mso-table-rspace:0}
                  img{border:0;outline:none;text-decoration:none;-ms-interpolation-mode:bicubic}
                  a[x-apple-data-detectors]{color:inherit!important;text-decoration:none!important}
                  @media (max-width:620px){
                    .px{padding-left:20px!important;padding-right:20px!important}
                    .h1{font-size:22px!important;line-height:28px!important}
                    .btn-t{width:100%%!important}
                    .btn-a{display:block!important;text-align:center!important}
                    .hero-num{font-size:34px!important;line-height:40px!important}
                  }
                  @media (prefers-color-scheme:dark){
                    .bg-page{background:#0B1220!important}
                    .bg-card{background:#111A2E!important}
                    .tile{background:#16213A!important;border-color:#24314D!important}
                    .rule{border-color:#24314D!important}
                    .t-ink{color:#E5ECF6!important}
                    .t-body{color:#B8C4D6!important}
                    .t-muted{color:#8A99B0!important}
                    .t-link{color:#8FB3FF!important}
                    .amber-bg{background:#2A2110!important;border-color:#5C4513!important}
                    .t-amber{color:#FBBF24!important}
                    .teal-bg{background:#0F2A27!important;border-color:#1F5A52!important}
                    .t-teal{color:#5EEAD4!important}
                  }
                  [data-ogsc] .t-ink{color:#E5ECF6!important}
                  [data-ogsc] .t-body{color:#B8C4D6!important}
                  [data-ogsc] .t-muted{color:#8A99B0!important}
                  [data-ogsb] .bg-card{background:#111A2E!important}
                </style>
                </head>
                <body class="bg-page" style="margin:0;padding:0;background:%s;">
                %s
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" class="bg-page" style="background:%s;">
                <tr><td align="center" style="padding:24px 8px;">
                <!--[if mso]><table role="presentation" width="600" cellpadding="0" cellspacing="0" border="0" align="center"><tr><td><![endif]-->
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" style="max-width:600px;margin:0 auto;">
                """.formatted(esc(title), PAGE, preheaderDiv(preheader, PAGE), PAGE);
    }

    private static String documentClose() {
        return """
                </table>
                <!--[if mso]></td></tr></table><![endif]-->
                </td></tr>
                </table>
                </body>
                </html>
                """;
    }

    /**
     * Hidden inbox-preview text. The trailing zero-width padding stops clients from filling the
     * rest of the preview with the first lines of the body.
     */
    private static String preheaderDiv(String preheader, String background) {
        return "<div style=\"display:none;max-height:0;max-width:0;overflow:hidden;mso-hide:all;font-size:1px;"
                + "line-height:1px;color:" + background + ";opacity:0;\">" + esc(preheader)
                + "&#847;&zwnj;&nbsp;".repeat(90) + "</div>";
    }

    /** Wordmark is live text; the mark is decoration, so images-off and screen readers read "Autolensio" once. */
    private static String header(String logoUrl) {
        String mark = logoUrl == null || logoUrl.isBlank()
                ? ""
                : "<td style=\"padding-right:10px;vertical-align:middle;\"><img src=\"" + esc(logoUrl)
                        + "\" width=\"30\" height=\"30\" alt=\"\" style=\"display:block;border-radius:6px;\"></td>";
        return """
                <tr><td class="px" style="background:%s;padding:18px 32px;border-radius:12px 12px 0 0;">
                  <table role="presentation" cellpadding="0" cellspacing="0" border="0"><tr>%s
                    <td style="vertical-align:middle;font-family:%s;font-size:18px;line-height:24px;font-weight:700;color:#FFFFFF;">Autolensio</td>
                  </tr></table>
                </td></tr>
                <tr><td style="height:3px;line-height:3px;font-size:0;background:%s;">&nbsp;</td></tr>
                """.formatted(NAVY, mark, FONT, BLUE);
    }

    private static String footer(EmailContext ctx, Footer f) {
        StringBuilder html = new StringBuilder(footLine(esc(f.reason()), 13, FOOT_TEXT));
        if (f.hasPreferences()) {
            String prefs = preferencesUrl(ctx);
            html.append(footLine(footLink(prefs, "Настройки на известията")
                    + " <span style=\"color:#64748B;\">·</span> "
                    + footLink(unsubscribeUrl(ctx, f), esc(f.unsubscribeLabel())), 13, FOOT_TEXT));
        }
        if (f.category() == EmailCategory.TRANSACTIONAL) {
            html.append(footLine("Въпроси? Отговорете на този имейл.", 13, FOOT_TEXT));
        }
        html.append(footLine(esc(ctx.legalLine()) + " · &copy; " + Year.now().getValue(), 12, FOOT_MUTED));
        return "<tr><td class=\"px\" style=\"background:" + NAVY
                + ";padding:22px 32px 16px;border-radius:0 0 12px 12px;\">" + html + "</td></tr>\n";
    }

    private static String preferencesUrl(EmailContext ctx) {
        return ctx.frontendUrl() + "/email-preferences?token=" + UNSUBSCRIBE_TOKEN;
    }

    private static String unsubscribeUrl(EmailContext ctx, Footer f) {
        return preferencesUrl(ctx) + "&amp;action=unsubscribe&amp;list=" + f.list();
    }

    private static String footLine(String html, int size, String color) {
        return "<p style=\"margin:0 0 8px;font-family:%s;font-size:%dpx;line-height:%dpx;color:%s;\">%s</p>"
                .formatted(FONT, size, size + 7, color, html);
    }

    private static String footLink(String href, String label) {
        return "<a href=\"" + href + "\" style=\"color:" + FOOT_TEXT + ";text-decoration:underline;\">" + label + "</a>";
    }

    /**
     * What the footer says and offers. {@code list} is the preference the unsubscribe link
     * switches off ({@code service} or {@code marketing}); null for categories with nothing to
     * unsubscribe from.
     */
    record Footer(EmailCategory category, String reason, String list, String unsubscribeLabel) {

        static Footer transactional(String reason) {
            return new Footer(EmailCategory.TRANSACTIONAL, reason, null, null);
        }

        static Footer consumer(String reason) {
            return new Footer(EmailCategory.CONSUMER, reason, null, null);
        }

        static Footer service(String reason, String unsubscribeLabel) {
            return new Footer(EmailCategory.SERVICE, reason, "service", unsubscribeLabel);
        }

        static Footer marketing(String reason) {
            return new Footer(EmailCategory.MARKETING, reason, "marketing", "Отписване");
        }

        boolean hasPreferences() {
            return list != null;
        }
    }

    // ---------------------------------------------------------------- components

    static String eyebrow(String text) {
        return "<p class=\"t-muted\" style=\"margin:0 0 6px;font-size:13px;line-height:18px;color:" + MUTED + ";\">"
                + text + "</p>\n";
    }

    static String h1(String text) {
        return "<h1 class=\"h1 t-ink\" style=\"margin:0 0 14px;font-family:" + FONT
                + ";font-size:24px;line-height:30px;font-weight:700;color:" + INK + ";\">" + text + "</h1>\n";
    }

    /** Small uppercase section label inside a body. */
    static String h2(String text) {
        return "<p class=\"t-ink\" style=\"margin:8px 0 4px;font-size:13px;line-height:18px;font-weight:700;"
                + "letter-spacing:.4px;text-transform:uppercase;color:" + INK + ";\">" + text + "</p>\n";
    }

    static String p(String html) {
        return p(html, 16);
    }

    static String p(String html, int marginBottom) {
        return "<p class=\"t-body\" style=\"margin:0 0 " + marginBottom + "px;font-size:16px;line-height:24px;color:"
                + BODY + ";\">" + html + "</p>\n";
    }

    /** Muted 14px line — fine print, fallbacks, reassurance. */
    static String small(String html) {
        return small(html, 16);
    }

    static String small(String html, int marginBottom) {
        return "<p class=\"t-muted\" style=\"margin:0 0 " + marginBottom + "px;font-size:14px;line-height:21px;color:"
                + MUTED + ";\">" + html + "</p>\n";
    }

    /** Car spec line under a heading ("2020 г. · 98 000 км · Дизел"). */
    static String subline(String html) {
        return "<p class=\"t-body\" style=\"margin:-8px 0 18px;font-size:15px;line-height:22px;color:" + BODY
                + ";\">" + html + "</p>\n";
    }

    static String strong(String html) {
        return "<strong class=\"t-ink\" style=\"color:" + INK + ";\">" + html + "</strong>";
    }

    static String muted(String html) {
        return "<span class=\"t-muted\" style=\"font-weight:400;color:" + MUTED + ";\">" + html + "</span>";
    }

    static String link(String href, String label) {
        return "<a class=\"t-link\" href=\"" + esc(href) + "\" style=\"color:" + LINK
                + ";font-weight:600;text-decoration:none;\">" + label + "</a>";
    }

    /** The one quiet text link allowed under the primary button. */
    static String secondaryLink(String href, String label) {
        return "<p style=\"margin:-12px 0 24px;font-size:15px;line-height:22px;\">" + link(href, label) + "</p>\n";
    }

    /** A link printed in full under the button, for clients that block the button. */
    static String rawLink(String href) {
        return "<a class=\"t-link\" href=\"" + esc(href) + "\" style=\"color:" + LINK + ";word-break:break-all;\">"
                + esc(href) + "</a>";
    }

    /** Bulletproof button: VML for Outlook, full-width on phones. One per email. */
    static String button(String href, String label) {
        String h = esc(href);
        return """
                <table role="presentation" class="btn-t" cellpadding="0" cellspacing="0" border="0" style="margin:8px 0 24px;"><tr><td>
                <!--[if mso]><v:roundrect xmlns:v="urn:schemas-microsoft-com:vml" xmlns:w="urn:schemas-microsoft-com:office:word" href="%1$s" style="height:48px;v-text-anchor:middle;width:280px;" arcsize="17%%" stroke="f" fillcolor="%3$s"><w:anchorlock/><center style="color:#FFFFFF;font-family:Arial,sans-serif;font-size:16px;font-weight:bold;">%2$s</center></v:roundrect><![endif]-->
                <!--[if !mso]><!--><a class="btn-a" href="%1$s" style="display:inline-block;background:%3$s;color:#FFFFFF;font-family:%4$s;font-size:16px;line-height:48px;font-weight:600;text-decoration:none;border-radius:8px;padding:0 28px;mso-hide:all;">%2$s</a><!--<![endif]-->
                </td></tr></table>
                """.formatted(h, label, BTN, FONT);
    }

    enum Tone { NEUTRAL, TEAL, AMBER }

    /** Boxed aside. Amber is reserved for warnings and security notices. */
    static String callout(Tone tone, String html) {
        String bg = switch (tone) { case AMBER -> AMBER_BG; case TEAL -> TEAL_BG; case NEUTRAL -> TILE; };
        String border = switch (tone) { case AMBER -> AMBER_BORDER; case TEAL -> TEAL_BORDER; case NEUTRAL -> BORDER; };
        String text = switch (tone) { case AMBER -> AMBER_TEXT; case TEAL -> TEAL_TEXT; case NEUTRAL -> BODY; };
        String bgClass = switch (tone) { case AMBER -> "amber-bg"; case TEAL -> "teal-bg"; case NEUTRAL -> "tile"; };
        String textClass = switch (tone) { case AMBER -> "t-amber"; case TEAL -> "t-teal"; case NEUTRAL -> "t-body"; };
        return """
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" class="%s" style="background:%s;border:1px solid %s;border-radius:10px;margin:0 0 20px;"><tr>
                <td class="%s" style="padding:14px 16px;font-size:15px;line-height:22px;color:%s;">%s</td></tr></table>
                """.formatted(bgClass, bg, border, textClass, text, html);
    }

    record Kpi(String label, String value, boolean warn) {
    }

    /** Up to three small figures side by side; they stay three-across down to 320px. One amber tile at most. */
    static String kpis(List<Kpi> items) {
        StringBuilder cells = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            Kpi kpi = items.get(i);
            int padLeft = i == 0 ? 0 : 4;
            int padRight = i == items.size() - 1 ? 0 : 4;
            String bg = kpi.warn() ? AMBER_BG : TILE;
            String border = kpi.warn() ? AMBER_BORDER : BORDER;
            String bgClass = kpi.warn() ? "amber-bg" : "tile";
            String labelColor = kpi.warn() ? AMBER_TEXT : MUTED;
            String labelClass = kpi.warn() ? "t-amber" : "t-muted";
            String valueColor = kpi.warn() ? AMBER_TEXT : INK;
            String valueClass = kpi.warn() ? "t-amber" : "t-ink";
            cells.append("""
                    <td width="%d%%" valign="top" style="padding:0 %dpx 0 %dpx;">
                    <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" class="%s" style="background:%s;border:1px solid %s;border-radius:10px;"><tr><td style="padding:10px 12px;">
                    <p class="%s" style="margin:0;font-size:13px;line-height:18px;color:%s;">%s</p>
                    <p class="%s" style="margin:2px 0 0;font-size:22px;line-height:28px;font-weight:700;color:%s;">%s</p>
                    </td></tr></table></td>
                    """.formatted(100 / items.size(), padRight, padLeft, bgClass, bg, border,
                    labelClass, labelColor, kpi.label(), valueClass, valueColor, kpi.value()));
        }
        return "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"margin:0 0 20px;\"><tr>"
                + cells + "</tr></table>\n";
    }

    /**
     * One car as one tappable block. The verdict is always a word as well as a colour, so it
     * survives colour blindness and dark-mode repainting.
     */
    record CarRow(String title, String verdict, String why, String facts, Tone tone, String href) {
    }

    static String carRows(List<CarRow> cars) {
        StringBuilder rows = new StringBuilder();
        for (CarRow car : cars) {
            String toneColor = car.tone() == Tone.AMBER ? AMBER_TEXT : car.tone() == Tone.TEAL ? TEAL_TEXT : BODY;
            String toneClass = car.tone() == Tone.AMBER ? "t-amber" : car.tone() == Tone.TEAL ? "t-teal" : "t-body";
            String why = car.why() == null || car.why().isBlank()
                    ? ""
                    : " <span class=\"t-body\" style=\"color:" + BODY + ";\">" + car.why() + "</span>";
            rows.append("""
                    <tr><td class="rule" style="padding:14px 0;border-bottom:1px solid %s;">
                    <a href="%s" style="text-decoration:none;display:block;">
                    <p class="t-ink" style="margin:0;font-size:16px;line-height:22px;font-weight:600;color:%s;">%s</p>
                    <p class="%s" style="margin:4px 0 0;font-size:15px;line-height:21px;color:%s;"><strong>%s</strong>%s</p>
                    <p class="t-body" style="margin:2px 0 0;font-size:14px;line-height:20px;color:%s;">%s &nbsp;<span class="t-link" style="color:%s;font-weight:600;">Вижте&nbsp;→</span></p>
                    </a></td></tr>
                    """.formatted(BORDER, esc(car.href()), INK, car.title(), toneClass, toneColor, car.verdict(), why,
                    BODY, car.facts(), LINK));
        }
        return "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" class=\"rule\" style=\"border-top:1px solid "
                + BORDER + ";margin:0 0 12px;\">" + rows + "</table>\n";
    }

    /** Ticked bullet list. */
    static String checklist(List<String> items) {
        StringBuilder rows = new StringBuilder();
        for (String item : items) {
            rows.append("<tr><td valign=\"top\" class=\"t-teal\" style=\"width:22px;padding:0 0 6px;font-size:16px;line-height:24px;color:")
                    .append(TEAL_TEXT).append(";font-weight:700;\">✓</td><td class=\"t-body\" style=\"padding:0 0 6px;font-size:16px;line-height:24px;color:")
                    .append(BODY).append(";\">").append(item).append("</td></tr>");
        }
        return "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"margin:0 0 14px;\">"
                + rows + "</table>\n";
    }

    /**
     * Three-step progress strip ("Регистрация → Потвърдете имейла → …"). {@code current} is the
     * zero-based step the reader is on; steps before it are ticked.
     */
    static String steps(List<String> labels, int current) {
        StringBuilder cells = new StringBuilder();
        for (int i = 0; i < labels.size(); i++) {
            boolean done = i < current;
            boolean now = i == current;
            String color = now ? INK : MUTED;
            String cls = now ? "t-ink" : "t-muted";
            cells.append("""
                    <td width="%d%%" valign="top" style="padding:0 4px;">
                    <p class="%s" style="margin:0;font-size:13px;line-height:18px;font-weight:%d;color:%s;">%s%s</p>
                    <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" style="margin-top:6px;"><tr><td style="height:4px;line-height:4px;font-size:0;border-radius:2px;background:%s;">&nbsp;</td></tr></table></td>
                    """.formatted(100 / labels.size(), cls, now ? 700 : 400, color, done ? "✓ " : "", labels.get(i),
                    done || now ? BLUE : BORDER));
        }
        return "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"margin:0 0 22px;\"><tr>"
                + cells + "</tr></table>\n";
    }

    /**
     * The consumer report's hero: the median as one big number, the days-to-sell line under it,
     * and low/high as a two-column row. Works at 320px without media queries — the old
     * three-tile row was what overflowed on phones.
     */
    static String priceBlock(String midLabel, String mid, boolean approximate, String dtsLine,
                             String lowLabel, String low, String highLabel, String high) {
        String approxTag = approximate
                ? " <span class=\"t-amber\" style=\"color:" + AMBER_TEXT
                        + ";text-transform:none;letter-spacing:0;font-weight:600;\">· ориентировъчно</span>"
                : "";
        String dts = dtsLine == null
                ? ""
                : "<p class=\"t-teal\" style=\"margin:0;font-size:15px;line-height:22px;color:" + TEAL_TEXT + ";\">"
                        + dtsLine + "</p>";
        return """
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" class="tile" style="background:%1$s;border:1px solid %2$s;border-radius:12px;margin:0 0 20px;">
                <tr><td style="padding:18px 18px 14px;">
                  <p class="t-muted" style="margin:0;font-size:13px;line-height:18px;font-weight:700;letter-spacing:.4px;text-transform:uppercase;color:%3$s;">%4$s%5$s</p>
                  <p class="hero-num t-ink" style="margin:4px 0 4px;font-size:40px;line-height:46px;font-weight:800;color:%6$s;">%7$s</p>
                  %8$s
                </td></tr>
                <tr><td class="rule" style="border-top:1px solid %2$s;padding:0;">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0"><tr>
                    <td width="50%%" class="rule" style="padding:12px 18px;border-right:1px solid %2$s;">
                      <p class="t-muted" style="margin:0;font-size:13px;line-height:18px;color:%3$s;">%9$s</p>
                      <p class="t-ink" style="margin:2px 0 0;font-size:19px;line-height:24px;font-weight:700;color:%6$s;">%10$s</p></td>
                    <td width="50%%" style="padding:12px 18px;">
                      <p class="t-muted" style="margin:0;font-size:13px;line-height:18px;color:%3$s;">%11$s</p>
                      <p class="t-ink" style="margin:2px 0 0;font-size:19px;line-height:24px;font-weight:700;color:%6$s;">%12$s</p></td>
                  </tr></table>
                </td></tr></table>
                """.formatted(TILE, BORDER, MUTED, midLabel, approxTag, INK, mid, dts, lowLabel, low, highLabel, high);
    }

    static String esc(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
