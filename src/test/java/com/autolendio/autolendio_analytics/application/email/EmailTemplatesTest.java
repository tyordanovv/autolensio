package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.domain.model.EmailMessage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EmailTemplatesTest {

    @Test
    void shouldBuildPasswordChangedEmailWithCorrectRecipientAndSubject() {
        EmailMessage msg = EmailTemplates.passwordChanged("alice@example.com", "Alice");

        assertEquals("alice@example.com", msg.to());
        assertEquals("Your password has been changed", msg.subject());
    }

    @Test
    void shouldIncludeFirstNameInPasswordChangedBody() {
        EmailMessage msg = EmailTemplates.passwordChanged("alice@example.com", "Alice");

        assertTrue(msg.htmlBody().contains("Alice"));
    }

    @Test
    void shouldProduceValidHtmlForPasswordChangedEmail() {
        EmailMessage msg = EmailTemplates.passwordChanged("alice@example.com", "Alice");

        assertTrue(msg.htmlBody().contains("<!DOCTYPE html>"));
        assertTrue(msg.htmlBody().contains("Password Changed"));
    }
}
