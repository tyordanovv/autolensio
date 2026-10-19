package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns a rendered email into the copy one recipient receives: their unsubscribe token in the
 * footer links, a click token on every app link, the open pixel, and the one-click
 * {@code List-Unsubscribe} header for SERVICE and MARKETING mail.
 *
 * <p>Click capture works through the app rather than a redirect endpoint: links keep pointing
 * straight at the dashboard (no extra hop, nothing that looks like a tracking redirect to spam
 * filters), and the app reports the {@code et} parameter once on load, then strips it from the
 * address bar so a link shared onward carries no token.
 */
public final class EmailDelivery {

    private EmailDelivery() {
    }

    public static EmailMessage forRecipient(EmailMessage message, EmailContext ctx,
                                            String unsubscribeToken, String trackingToken) {
        String html = message.htmlBody();
        if (unsubscribeToken != null) {
            html = html.replace(EmailBrand.UNSUBSCRIBE_TOKEN, unsubscribeToken);
        }
        if (trackingToken != null) {
            html = tagAppLinks(html, ctx.frontendUrl(), trackingToken);
            html = appendPixel(html, ctx.apiBaseUrl() + "/api/public/email-tracking/" + trackingToken);
        }
        EmailMessage personalized = message.withHtmlBody(html);
        String list = switch (message.category()) {
            case SERVICE -> "service";
            case MARKETING -> "marketing";
            case TRANSACTIONAL, CONSUMER -> null;
        };
        if (list != null && unsubscribeToken != null) {
            personalized = personalized.withListUnsubscribe(oneClickUnsubscribeUrl(ctx, unsubscribeToken, list));
        }
        return personalized;
    }

    /** RFC 8058 target: a POST here unsubscribes with no page and no login. */
    public static String oneClickUnsubscribeUrl(EmailContext ctx, String unsubscribeToken, String list) {
        return ctx.apiBaseUrl() + "/api/public/email-preferences/unsubscribe?token=" + unsubscribeToken + "&list=" + list;
    }

    /** Adds {@code et=<token>} to every link into the dashboard except the preferences page. */
    static String tagAppLinks(String html, String frontendUrl, String trackingToken) {
        Pattern appLink = Pattern.compile("href=\"(" + Pattern.quote(frontendUrl) + "[^\"]*)\"");
        Matcher m = appLink.matcher(html);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String href = m.group(1);
            String tagged = href.contains("/email-preferences")
                    ? href
                    : href + (href.contains("?") ? "&amp;" : "?") + "et=" + trackingToken;
            m.appendReplacement(out, Matcher.quoteReplacement("href=\"" + tagged + "\""));
        }
        m.appendTail(out);
        return out.toString();
    }

    static String appendPixel(String html, String pixelUrl) {
        String pixel = "<img src=\"" + pixelUrl + "\" width=\"1\" height=\"1\" alt=\"\" style=\"border:0;height:1px;width:1px;\">";
        int bodyClose = html.toLowerCase().lastIndexOf("</body>");
        return bodyClose >= 0 ? html.substring(0, bodyClose) + pixel + html.substring(bodyClose) : html + pixel;
    }

    /** Whether a category needs the recipient's consent flag, and which one. */
    static boolean consented(EmailCategory category, boolean serviceNotifications, boolean marketingConsent) {
        return switch (category) {
            case SERVICE -> serviceNotifications;
            case MARKETING -> marketingConsent;
            case TRANSACTIONAL, CONSUMER -> true;
        };
    }
}
