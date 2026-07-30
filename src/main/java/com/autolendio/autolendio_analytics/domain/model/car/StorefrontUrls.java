package com.autolendio.autolendio_analytics.domain.model.car;

/**
 * Canonicalizes mobile.bg dealer storefront URLs to the one form both sides of the
 * integration agree on: {@code https://<host>.mobile.bg} — https scheme, lowercase,
 * no trailing slash.
 *
 * <p>This is a cross-language contract: the scraper's {@code normalize_storefront_url}
 * (autolensio-scraper, {@code scrapers/mobile_bg/parsers.py}) must implement the exact
 * same algorithm, because {@code users.storefront_url} written here is matched by string
 * equality against {@code car_offers.dealer_url} written there. Change both together or
 * neither.
 */
public final class StorefrontUrls {

    private StorefrontUrls() {
    }

    public static String normalize(String url) {
        if (url == null) {
            return null;
        }
        String normalized = url.trim();
        if (normalized.isEmpty()) {
            return null;
        }
        if (normalized.startsWith("//")) {
            normalized = "https:" + normalized;
        } else if (normalized.startsWith("http://")) {
            normalized = "https://" + normalized.substring("http://".length());
        }
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        // Whole-string lowercase is safe: storefront URLs are host-only, and hosts are
        // case-insensitive.
        return normalized.toLowerCase();
    }
}
