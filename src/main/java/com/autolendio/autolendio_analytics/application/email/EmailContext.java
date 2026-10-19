package com.autolendio.autolendio_analytics.application.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Deployment-specific values every template needs: where links point, the logo, and the
 * company identity printed in the footer. One bean instead of four {@code @Value}s repeated
 * across every template class.
 *
 * <p>The legal identity is optional configuration because the company details are not final
 * yet; while any part is blank the footer prints just the brand and year rather than a
 * half-filled line with placeholders in it.
 */
@Component
public class EmailContext {

    private final String logoUrl;
    private final String frontendUrl;
    private final String siteUrl;
    private final String apiBaseUrl;
    private final String legalCompanyName;
    private final String legalEik;
    private final String legalAddress;

    public EmailContext(
            @Value("${app.mail.logo-url:}") String logoUrl,
            @Value("${app.frontend-url}") String frontendUrl,
            @Value("${app.consumer-report.site-url:https://autolensio.com}") String siteUrl,
            @Value("${app.api-base-url}") String apiBaseUrl,
            @Value("${app.mail.legal.company-name:}") String legalCompanyName,
            @Value("${app.mail.legal.eik:}") String legalEik,
            @Value("${app.mail.legal.address:}") String legalAddress) {
        this.logoUrl = logoUrl;
        this.frontendUrl = stripSlash(frontendUrl);
        this.siteUrl = stripSlash(siteUrl);
        this.apiBaseUrl = stripSlash(apiBaseUrl);
        this.legalCompanyName = legalCompanyName;
        this.legalEik = legalEik;
        this.legalAddress = legalAddress;
    }

    public String logoUrl() {
        return logoUrl;
    }

    public String frontendUrl() {
        return frontendUrl;
    }

    public String siteUrl() {
        return siteUrl;
    }

    public String apiBaseUrl() {
        return apiBaseUrl;
    }

    /** {@code path} in the dealer app, tagged with UTM parameters. */
    public String app(String path, Utm utm) {
        return utm.appendTo(frontendUrl + path);
    }

    /** {@code path} on the marketing site, tagged with UTM parameters. */
    public String site(String path, Utm utm) {
        return utm.appendTo(siteUrl + path);
    }

    /** "Autolensio · Company · ЕИК … · address" when configured, just "Autolensio" otherwise. */
    public String legalLine() {
        if (isBlank(legalCompanyName) || isBlank(legalEik) || isBlank(legalAddress)) {
            return "Autolensio";
        }
        return "Autolensio · " + legalCompanyName + " · ЕИК " + legalEik + " · " + legalAddress;
    }

    /** Path segment escaping for deep links built from car names ("3 Series" → "3%20Series"). */
    public static String pathSegment(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String stripSlash(String url) {
        return url != null && url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * Campaign tags for one link. {@code medium} follows the email category
     * ({@code tx|service|mkt|consumer}) so app analytics can split traffic the same way the
     * consent model does.
     */
    public record Utm(String medium, String campaign, String content) {

        public static Utm of(String medium, String campaign) {
            return new Utm(medium, campaign, null);
        }

        public Utm content(String newContent) {
            return new Utm(medium, campaign, newContent);
        }

        String appendTo(String url) {
            String query = "utm_source=email&utm_medium=" + medium + "&utm_campaign=" + campaign
                    + (content != null ? "&utm_content=" + content : "");
            return url + (url.contains("?") ? "&" : "?") + query;
        }
    }
}
