package com.autolendio.autolendio_analytics.domain.port.out.car;

/**
 * Persists the dealer's marketplace storefront URL on their user row. Written only after a
 * successful storefront scan, so a URL that can't actually be scanned never registers; the
 * scraper reads users.storefront_url once per nightly run to auto-map new offers.
 */
public interface DealerStorefrontCommandPort {

    /** Expects a URL already canonicalized by {@code StorefrontUrls.normalize}. */
    void saveStorefrontUrl(String userId, String normalizedUrl);
}
