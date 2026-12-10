package com.autolendio.autolendio_analytics.domain.model.car;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Mirrors the scraper's {@code normalize_storefront_url} test cases (autolensio-scraper) —
 * the two implementations must agree byte-for-byte, since users.storefront_url and
 * car_offers.dealer_url are matched by string equality.
 */
class StorefrontUrlsTest {

    @Test
    void stripsTrailingSlash() {
        assertEquals("https://chaikacars2026.mobile.bg",
                StorefrontUrls.normalize("https://chaikacars2026.mobile.bg/"));
    }

    @Test
    void lowercasesTheHost() {
        assertEquals("https://chaikacars2026.mobile.bg",
                StorefrontUrls.normalize("https://ChaikaCars2026.Mobile.BG"));
    }

    @Test
    void upgradesHttpToHttps() {
        assertEquals("https://x.mobile.bg", StorefrontUrls.normalize("http://x.mobile.bg"));
    }

    @Test
    void resolvesProtocolRelativeUrls() {
        assertEquals("https://chaikacars2026.mobile.bg",
                StorefrontUrls.normalize("//chaikacars2026.mobile.bg"));
    }

    @Test
    void alreadyNormalizedInputIsUnchanged() {
        assertEquals("https://x.mobile.bg", StorefrontUrls.normalize("https://x.mobile.bg"));
    }

    @Test
    void trimsSurroundingWhitespace() {
        assertEquals("https://x.mobile.bg", StorefrontUrls.normalize("  https://x.mobile.bg/  "));
    }

    @Test
    void nullAndBlankBecomeNull() {
        assertNull(StorefrontUrls.normalize(null));
        assertNull(StorefrontUrls.normalize("   "));
    }

    @Test
    void dealerSubdomainOfMobileBgIsAStorefront() {
        assertTrue(StorefrontUrls.isStorefront("https://autotrade95.mobile.bg"));
    }

    @Test
    void anythingElseIsNotAStorefront() {
        assertFalse(StorefrontUrls.isStorefront("https://www.mobile.bg/obiava-123"));
        assertFalse(StorefrontUrls.isStorefront("https://autotrade95.mobile.bg.evil.com"));
        assertFalse(StorefrontUrls.isStorefront("https://cars.bg"));
        assertFalse(StorefrontUrls.isStorefront("autotrade95"));
        assertFalse(StorefrontUrls.isStorefront(null));
    }
}
