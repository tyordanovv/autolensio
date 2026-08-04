package com.autolendio.autolendio_analytics.application.email;

/**
 * Shared visual language for every outbound email: colors, font stack, and the
 * header/footer/button/callout snippets. Pulled out so {@link EmailTemplates},
 * {@link ConsumerReportEmailTemplates} and {@link BestSellerEmailTemplates} render
 * one consistent brand instead of three copies of the same wrapper markup drifting
 * apart. Colors are the actual brand tokens (navy + teal from the logo, the app's
 * primary blue) rather than default Tailwind swatches, and deliberately avoid a
 * different accent color per callout type — that "one color per box" pattern reads
 * as generated rather than designed.
 */
final class EmailBrand {

    private EmailBrand() {}

    static final String FONT =
            "-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif";

    /** Header/footer bookend — the logo's own background, so the mark sits with no visible edge. */
    static final String NAVY = "#0E1A32";
    /** Accent bar under the header and the price-band highlight border — from the logo's hex icon. */
    static final String TEAL = "#17B199";
    static final String TEAL_TINT_BG = "#ECFBF8";
    static final String TEAL_BORDER = "#8FE0D1";
    static final String TEAL_TEXT = "#0F6E60";
    /** App primary (hsl(199 89% 38%) in login-anchor's theme), not a generic Tailwind blue. */
    static final String BLUE = "#0B84B7";
    static final String BLUE_TINT_BG = "#EAF6FB";

    static final String INK = "#0F172A";
    static final String BODY_TEXT = "#334155";
    static final String MUTED_TEXT = "#64748B";
    static final String MUTED_ON_NAVY = "#94A3B8";
    static final String BORDER = "#E2E8F0";
    static final String SURFACE = "#F8FAFC";
    static final String PAGE_BG = "#F1F5F9";
    static final String CARD_BG = "#ffffff";

    static final String AMBER_BG = "#FFFBEB";
    static final String AMBER_BORDER = "#FDE68A";
    static final String AMBER_TEXT = "#92400E";

    static String documentOpen(String title) {
        return """
                <!DOCTYPE html>
                <html lang="bg">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                  <title>%s</title>
                </head>
                <body style="margin:0;padding:0;background-color:%s;font-family:%s;">
                  <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:%s;padding:40px 0;">
                    <tr>
                      <td align="center">
                        <table width="600" cellpadding="0" cellspacing="0" style="background-color:%s;border-radius:12px;overflow:hidden;box-shadow:0 8px 30px rgba(15,23,42,0.08);">
                """.formatted(esc(title), PAGE_BG, FONT, PAGE_BG, CARD_BG);
    }

    static String documentClose() {
        return """
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """;
    }

    /** Logo badge + wordmark on the navy masthead, or a plain text wordmark when no logo is configured. */
    static String header(String logoUrl) {
        String brandMark = (logoUrl == null || logoUrl.isBlank())
                ? "<h1 style=\"margin:0;color:#ffffff;font-size:21px;font-weight:700;letter-spacing:-0.2px;font-family:"
                        + FONT + ";\">Autolensio</h1>"
                : """
                        <table cellpadding="0" cellspacing="0">
                          <tr>
                            <td style="padding-right:12px;">
                              <img src="%s" alt="Autolensio" width="36" height="36" style="display:block;border:0;border-radius:8px;"/>
                            </td>
                            <td style="color:#ffffff;font-size:19px;font-weight:700;letter-spacing:-0.2px;font-family:%s;vertical-align:middle;">
                              Autolensio
                            </td>
                          </tr>
                        </table>
                        """.formatted(esc(logoUrl), FONT);
        return """
                <tr>
                  <td style="background-color:%s;padding:26px 40px;">
                    %s
                  </td>
                </tr>
                <tr>
                  <td style="padding:0;">
                    <table width="100%%" cellpadding="0" cellspacing="0"><tr>
                      <td style="height:3px;line-height:3px;font-size:0;background-color:%s;">&nbsp;</td>
                    </tr></table>
                  </td>
                </tr>
                """.formatted(NAVY, brandMark, TEAL);
    }

    /** Navy footer bookend. {@code extraLine} is an optional pre-rendered line of HTML shown above the copyright. */
    static String footer(String extraLine) {
        String extra = (extraLine == null || extraLine.isBlank())
                ? ""
                : "<p style=\"margin:0 0 8px;color:" + MUTED_ON_NAVY
                        + ";font-size:12px;text-align:center;line-height:1.6;\">" + extraLine + "</p>";
        return """
                <tr>
                  <td style="background-color:%s;padding:28px 40px;">
                    %s
                    <p style="margin:0;color:%s;font-size:12px;text-align:center;">
                      &copy; 2026 Autolensio. Всички права запазени.
                    </p>
                  </td>
                </tr>
                """.formatted(NAVY, extra, MUTED_ON_NAVY);
    }

    static String button(String href, String label) {
        return """
                <table cellpadding="0" cellspacing="0" style="margin-bottom:8px;">
                  <tr>
                    <td style="border-radius:8px;background-color:%s;">
                      <a href="%s" style="display:inline-block;padding:14px 28px;color:#ffffff;font-size:15px;font-weight:600;text-decoration:none;border-radius:8px;font-family:%s;">
                        %s
                      </a>
                    </td>
                  </tr>
                </table>
                """.formatted(BLUE, esc(href), FONT, label);
    }

    /** A quiet aside — thin accent rule, no filled background. For asides that don't need to alarm anyone. */
    static String note(String html) {
        return """
                <table width="100%%" cellpadding="0" cellspacing="0" style="margin:0 0 24px;">
                  <tr>
                    <td style="padding:2px 0 2px 16px;border-left:3px solid %s;color:%s;font-size:13px;line-height:1.6;">
                      %s
                    </td>
                  </tr>
                </table>
                """.formatted(BLUE, BODY_TEXT, html);
    }

    /** A positive data highlight (days-to-sell, etc.) — teal, not the generic Tailwind green. */
    static String statHighlight(String html) {
        return """
                <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:%s;border:1px solid %s;border-radius:10px;margin-bottom:28px;">
                  <tr>
                    <td style="padding:16px 20px;color:%s;font-size:14px;line-height:1.6;">
                      %s
                    </td>
                  </tr>
                </table>
                """.formatted(TEAL_TINT_BG, TEAL_BORDER, TEAL_TEXT, html);
    }

    /** The one genuine warning treatment, reserved for security notices and low-confidence data. */
    static String caution(String html) {
        return """
                <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:%s;border:1px solid %s;border-radius:10px;margin-bottom:24px;">
                  <tr>
                    <td style="padding:16px 20px;color:%s;font-size:14px;line-height:1.6;">
                      %s
                    </td>
                  </tr>
                </table>
                """.formatted(AMBER_BG, AMBER_BORDER, AMBER_TEXT, html);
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
