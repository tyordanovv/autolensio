package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmailTemplatesTest {

    private final EmailTemplates templates = new EmailTemplates(EmailTestContext.ctx());

    private static User dealer() {
        return User.create("ivan@example.com", "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy", "Иван", "Петров", null, false, null, null, "v1", true);
    }

    @Test
    void passwordChangedNamesTheTimeInSofiaAndOffersAReset() {
        // 2026-10-17 18:30 UTC is 21:30 in Sofia (EEST)
        EmailMessage msg = templates.passwordChanged("alice@example.com", "Alice", Instant.parse("2026-10-17T18:30:00Z"));

        assertEquals("alice@example.com", msg.to());
        assertEquals("Паролата ви за Autolensio е сменена", msg.subject());
        assertTrue(msg.htmlBody().contains("Alice"));
        assertTrue(msg.htmlBody().contains("17.10.2026"));
        assertTrue(msg.htmlBody().contains("21:30"));
        assertTrue(msg.htmlBody().contains(EmailTestContext.FRONTEND + "/forgot-password?utm_source=email"));
    }

    @Test
    void accountEmailsNeverTellPeopleNotToReply() {
        String changed = templates.passwordChanged("a@example.com", "A", Instant.now()).htmlBody();
        String reset = templates.passwordResetRequest("a@example.com", "A", "http://x/reset-password?token=t").htmlBody();

        for (String html : new String[]{changed, reset}) {
            assertFalse(html.contains("не отговаряй"));
            assertFalse(html.contains("/а"), "no gendered slash constructions");
            assertTrue(html.contains("Отговорете на този имейл"));
        }
    }

    @Test
    void passwordResetKeepsTheRawLinkAndTagsTheButton() {
        String link = "http://localhost:3000/reset-password?token=abc123";
        EmailMessage msg = templates.passwordResetRequest("bob@example.com", "Bob", link);

        assertEquals("Нова парола за Autolensio", msg.subject());
        assertTrue(msg.htmlBody().contains("Bob"));
        assertTrue(msg.htmlBody().contains(link + "&amp;utm_source=email&amp;utm_medium=tx&amp;utm_campaign=password_reset"));
        assertTrue(msg.htmlBody().contains(">" + link + "</a>"), "fallback link is printed untagged");
    }

    @Test
    void everyEmailHasAPreheaderAndTheFluidShell() {
        String html = templates.passwordResetRequest("b@example.com", "B", "http://x/r?token=t").htmlBody();

        assertTrue(html.contains("Линкът важи 1 час. Не сте го поискали?"));
        assertTrue(html.contains("max-width:600px"));
        assertFalse(html.replaceAll("(?s)<!--\\[if mso].*?<!\\[endif]-->", "").contains("width=\"600\""),
                "no fixed-width card outside the Outlook ghost table");
        assertTrue(html.contains("prefers-color-scheme:dark"));
        assertTrue(html.contains("role=\"presentation\""));
    }

    @Test
    void verificationForADealerWithoutStorefrontSellsTheProfile() {
        EmailMessage msg = templates.emailVerification(dealer(), "https://x/verify-email?token=t");

        assertEquals("Потвърдете имейла си за Autolensio", msg.subject());
        assertEquals(EmailCategory.TRANSACTIONAL, msg.category());
        assertTrue(msg.htmlBody().contains("Здравейте, Иван!"));
        assertTrue(msg.htmlBody().contains("utm_content=dealer"));
        assertFalse(msg.htmlBody().contains("Гараж"));
    }

    @Test
    void verificationForADealerWithStorefrontPromisesTheirCars() {
        User user = dealer().withPendingStorefrontUrl("https://superauto.mobile.bg");

        EmailMessage msg = templates.emailVerification(user, "https://x/verify-email?token=t");

        assertEquals("Потвърдете имейла и заредете колите си", msg.subject());
        assertTrue(msg.htmlBody().contains("superauto.mobile.bg"));
        assertFalse(msg.htmlBody().contains("https://superauto.mobile.bg"), "host only, no scheme");
        assertTrue(msg.htmlBody().contains("Зареждаме колите ви"));
    }

    @Test
    void verificationForACarrierSaysNothingAboutCars() {
        User carrier = dealer().asCarrier("Транс ООД", "София", null);

        EmailMessage msg = templates.emailVerification(carrier, "https://x/verify-email?token=t");

        assertTrue(msg.htmlBody().contains("Транс ООД"));
        assertTrue(msg.htmlBody().contains("публикувате курсове"));
        assertFalse(msg.htmlBody().contains("Гараж"));
        assertTrue(msg.htmlBody().contains("utm_content=carrier"));
    }

    @Test
    void secondVerificationReminderSaysItIsTheLast() {
        String first = templates.verificationReminder(dealer(), "https://x/v?token=t", 1).htmlBody();
        String second = templates.verificationReminder(dealer(), "https://x/v?token=t", 2).htmlBody();

        assertTrue(first.contains("след още един няма да ви пишем"));
        assertTrue(second.contains("няма да ви пишем повече"));
    }

    @Test
    void footerShowsLegalIdentityOnlyWhenFullyConfigured() {
        String bare = templates.passwordResetRequest("a@example.com", "A", "http://x").htmlBody();
        String full = new EmailTemplates(EmailTestContext.withLegal("Автоленс ЕООД", "123456789", "София"))
                .passwordResetRequest("a@example.com", "A", "http://x").htmlBody();

        assertFalse(bare.contains("ЕИК"));
        assertTrue(full.contains("Autolensio · Автоленс ЕООД · ЕИК 123456789 · София"));
        assertTrue(full.contains("&copy; " + java.time.Year.now().getValue()));
    }

    @Test
    void escapesNamesTypedAtRegistration() {
        EmailMessage msg = templates.passwordResetRequest("a@example.com", "<b>x</b>", "http://x");

        assertFalse(msg.htmlBody().contains("<b>x</b>"));
        assertTrue(msg.htmlBody().contains("&lt;b&gt;x&lt;/b&gt;"));
    }
}
