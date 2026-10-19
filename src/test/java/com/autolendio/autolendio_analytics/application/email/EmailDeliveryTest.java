package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmailDeliveryTest {

    private static final String HTML = "<html><body>"
            + "<a href=\"https://dashboard.autolensio.com/garage?utm_source=email\">G</a>"
            + "<a href=\"https://dashboard.autolensio.com/garage\">plain</a>"
            + "<a href=\"https://autolensio.com/kupuvam\">site</a>"
            + "<a href=\"https://dashboard.autolensio.com/email-preferences?token={{unsubscribeToken}}\">P</a>"
            + "</BODY></html>";

    private static EmailMessage message(EmailCategory category) {
        return new EmailMessage("to@example.com", "S", HTML).withCategory(category);
    }

    @Test
    void tagsOnlyDashboardLinksAndNeverThePreferencesPage() {
        String html = EmailDelivery.forRecipient(message(EmailCategory.SERVICE), EmailTestContext.ctx(), "unsub", "trk")
                .htmlBody();

        assertTrue(html.contains("/garage?utm_source=email&amp;et=trk\""));
        assertTrue(html.contains("/garage?et=trk\""));
        assertTrue(html.contains("href=\"https://autolensio.com/kupuvam\""), "marketing-site links stay untouched");
        assertTrue(html.contains("email-preferences?token=unsub\""));
        assertFalse(html.contains("email-preferences?token=unsub&amp;et="));
    }

    @Test
    void addsTheOpenPixelBeforeTheClosingBodyTagWhateverItsCase() {
        String html = EmailDelivery.forRecipient(message(EmailCategory.TRANSACTIONAL), EmailTestContext.ctx(), "u", "trk")
                .htmlBody();

        int pixel = html.indexOf("<img src=\"https://api.autolensio.com/api/public/email-tracking/trk\"");
        assertTrue(pixel > 0);
        assertTrue(pixel < html.toLowerCase().lastIndexOf("</body>"));
    }

    @Test
    void oneClickHeaderOnlyForServiceAndMarketing() {
        assertEquals("https://api.autolensio.com/api/public/email-preferences/unsubscribe?token=u&list=service",
                EmailDelivery.forRecipient(message(EmailCategory.SERVICE), EmailTestContext.ctx(), "u", "t")
                        .listUnsubscribeUrl());
        assertEquals("https://api.autolensio.com/api/public/email-preferences/unsubscribe?token=u&list=marketing",
                EmailDelivery.forRecipient(message(EmailCategory.MARKETING), EmailTestContext.ctx(), "u", "t")
                        .listUnsubscribeUrl());
        assertNull(EmailDelivery.forRecipient(message(EmailCategory.TRANSACTIONAL), EmailTestContext.ctx(), "u", "t")
                .listUnsubscribeUrl());
        assertNull(EmailDelivery.forRecipient(message(EmailCategory.CONSUMER), EmailTestContext.ctx(), "u", "t")
                .listUnsubscribeUrl());
    }

    @Test
    void consentFollowsTheCategory() {
        assertTrue(EmailDelivery.consented(EmailCategory.TRANSACTIONAL, false, false));
        assertFalse(EmailDelivery.consented(EmailCategory.SERVICE, false, true));
        assertTrue(EmailDelivery.consented(EmailCategory.SERVICE, true, false));
        assertFalse(EmailDelivery.consented(EmailCategory.MARKETING, true, false));
    }
}
