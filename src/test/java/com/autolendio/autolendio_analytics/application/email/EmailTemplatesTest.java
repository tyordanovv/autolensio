package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EmailTemplatesTest {

    private final EmailTemplates templates = new EmailTemplates("");

    @Test
    void shouldBuildPasswordChangedEmailWithCorrectRecipientAndSubject() {
        EmailMessage msg = templates.passwordChanged("alice@example.com", "Alice");

        assertEquals("alice@example.com", msg.to());
        assertEquals("Паролата ти беше сменена", msg.subject());
    }

    @Test
    void shouldIncludeFirstNameInPasswordChangedBody() {
        EmailMessage msg = templates.passwordChanged("alice@example.com", "Alice");

        assertTrue(msg.htmlBody().contains("Alice"));
    }

    @Test
    void shouldProduceValidHtmlForPasswordChangedEmail() {
        EmailMessage msg = templates.passwordChanged("alice@example.com", "Alice");

        assertTrue(msg.htmlBody().contains("<!DOCTYPE html>"));
        assertTrue(msg.htmlBody().contains("Паролата беше сменена"));
    }

    @Test
    void shouldBuildPasswordResetRequestEmailWithCorrectRecipientAndSubject() {
        EmailMessage msg = templates.passwordResetRequest(
                "bob@example.com", "Bob", "http://localhost:3000/reset-password?token=abc123");

        assertEquals("bob@example.com", msg.to());
        assertTrue(msg.subject().contains("Смени паролата си в Autolensio"));
    }

    @Test
    void shouldIncludeFirstNameAndLinkInPasswordResetRequestBody() {
        String link = "http://localhost:3000/reset-password?token=abc123";
        EmailMessage msg = templates.passwordResetRequest("bob@example.com", "Bob", link);

        assertTrue(msg.htmlBody().contains("Bob"));
        assertTrue(msg.htmlBody().contains(link));
    }

    @Test
    void shouldProduceValidHtmlForPasswordResetRequestEmail() {
        EmailMessage msg = templates.passwordResetRequest(
                "bob@example.com", "Bob", "http://localhost:3000/reset-password?token=abc123");

        assertTrue(msg.htmlBody().contains("<!DOCTYPE html>"));
        assertTrue(msg.htmlBody().contains("Смяна на парола"));
    }
}
