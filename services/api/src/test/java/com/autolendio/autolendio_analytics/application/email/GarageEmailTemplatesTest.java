package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.email.GarageEmailTemplates.CarHighlight;
import com.autolendio.autolendio_analytics.application.email.GarageEmailTemplates.ImportDone;
import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GarageEmailTemplatesTest {

    private final GarageEmailTemplates templates = new GarageEmailTemplates(EmailTestContext.ctx(), "Тихомир");

    private static final CarHighlight BMW = new CarHighlight("BMW 320d · 2019", "Застояла · 118 дни",
            "— по-дълго от 9 от 10 подобни обяви", "Цена 27 900 € · пазар 25 400 € (+10%)", true, "imported:8812");

    @Test
    void importDoneLeadsWithCountsAndTheOneCarWorthALook() {
        EmailMessage msg = templates.importDone("d@example.com",
                new ImportDone("https://superauto.mobile.bg", 23, 14, 5, 3, 3, BMW, 2, false));

        assertEquals("23 коли са в Гаража. 3 искат внимание", msg.subject());
        assertEquals(EmailMessage.Sender.GARAGE, msg.sender());
        assertEquals(EmailCategory.TRANSACTIONAL, msg.category());
        String html = msg.htmlBody();
        assertTrue(html.contains("superauto.mobile.bg"));
        assertTrue(html.contains("2 капарирани отбелязахме като продадени."));
        assertTrue(html.contains(EmailTestContext.FRONTEND + "/garage?car=imported:8812&amp;utm_source=email"));
        assertTrue(html.contains("Отворете Гаража"));
    }

    @Test
    void importDoneWithNothingToFlagHasAQuietSubjectAndNoCarRow() {
        EmailMessage msg = templates.importDone("d@example.com",
                new ImportDone("https://x.mobile.bg", 4, 4, 0, 0, 0, null, 0, true));

        assertEquals("4 коли са в Гаража ви", msg.subject());
        assertFalse(msg.htmlBody().contains("garage?car="));
        assertTrue(msg.htmlBody().contains("Част от страницата не се отвори"));
    }

    @Test
    void singleCarGrammar() {
        assertEquals("1 кола е в Гаража ви", templates.importDone("d@example.com",
                new ImportDone("https://x.mobile.bg", 1, 1, 0, 0, 0, null, 0, false)).subject());
    }

    @Test
    void importFailedOffersARetryAndAHumanFallback() {
        EmailMessage msg = templates.importFailed("d@example.com", "https://x.mobile.bg");

        assertTrue(msg.htmlBody().contains("/garage?import=1&amp;utm_source=email"));
        assertTrue(msg.htmlBody().contains("Или ни отговорете с линка"));
    }

    @Test
    void storefrontNudgeIsAServiceEmailWithAnHtmlExample() {
        EmailMessage msg = templates.storefrontNudge("d@example.com", "Иван");

        assertEquals(EmailCategory.SERVICE, msg.category());
        assertTrue(msg.htmlBody().contains("Пример от Гаража"));
        assertFalse(msg.htmlBody().contains("<img src=\"http"), "no images: abv.bg blocks them");
        assertTrue(msg.htmlBody().contains("list=service"));
        assertTrue(msg.htmlBody().contains("Без напомняния за настройка"));
    }

    @Test
    void founderNudgeReadsLikeAPersonButKeepsTheRules() {
        EmailMessage msg = templates.founderNudge("d@example.com", "Иван");

        assertEquals(EmailMessage.Sender.PERSONAL, msg.sender());
        assertEquals("Да ви помогна ли с Гаража?", msg.subject());
        String html = msg.htmlBody();
        assertFalse(html.contains("bg-card"), "no branded card");
        assertTrue(html.contains("Поздрави,<br>Тихомир"));
        assertTrue(html.contains("list=service"));
        assertTrue(html.contains("Пратете ми линка"), "preheader");
    }
}
