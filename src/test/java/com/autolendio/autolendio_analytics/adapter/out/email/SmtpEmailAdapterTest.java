package com.autolendio.autolendio_analytics.adapter.out.email;

import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.infrastructure.mail.MailProperties;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SmtpEmailAdapterTest {

    @Mock private JavaMailSender mailSender;
    @Mock private MailProperties mailProperties;

    @InjectMocks private SmtpEmailAdapter adapter;

    private MimeMessage blankMime() {
        return new MimeMessage(Session.getInstance(new Properties()));
    }

    @Test
    void shouldDelegateToMailSender() {
        when(mailSender.createMimeMessage()).thenReturn(blankMime());
        when(mailProperties.fromAddress()).thenReturn("noreply@autolensio.com");
        when(mailProperties.fromName()).thenReturn("Autolensio");

        adapter.send(new EmailMessage("to@example.com", "Subject", "<p>Body</p>"));

        verify(mailSender).send(any(MimeMessage.class));
    }

    @Test
    void shouldSendSynchronouslyViaSendSync() {
        when(mailSender.createMimeMessage()).thenReturn(blankMime());
        when(mailProperties.fromAddress()).thenReturn("noreply@autolensio.com");
        when(mailProperties.fromName()).thenReturn("Autolensio");

        adapter.sendSync(new EmailMessage("to@example.com", "Subject", "<p>Body</p>"));

        verify(mailSender).send(any(MimeMessage.class));
    }

    @Test
    void shouldWrapSendSyncFailureInRuntimeException() {
        when(mailSender.createMimeMessage()).thenReturn(blankMime());
        when(mailProperties.fromAddress()).thenReturn("noreply@autolensio.com");
        when(mailProperties.fromName()).thenReturn("Autolensio");
        doThrow(new MailSendException("SMTP error")).when(mailSender).send(any(MimeMessage.class));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> adapter.sendSync(new EmailMessage("to@example.com", "Subject", "<p>Body</p>")));

        assertEquals("Email delivery failed", ex.getMessage());
    }

    @Test
    void shouldWrapMailExceptionInRuntimeException() {
        when(mailSender.createMimeMessage()).thenReturn(blankMime());
        when(mailProperties.fromAddress()).thenReturn("noreply@autolensio.com");
        when(mailProperties.fromName()).thenReturn("Autolensio");
        doThrow(new MailSendException("SMTP error")).when(mailSender).send(any(MimeMessage.class));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> adapter.send(new EmailMessage("to@example.com", "Subject", "<p>Body</p>")));

        assertEquals("Email delivery failed", ex.getMessage());
    }

    @Test
    void sendsTextAndHtmlWithReplyToAndOneClickHeaders() throws Exception {
        MimeMessage mime = blankMime();
        when(mailSender.createMimeMessage()).thenReturn(mime);
        when(mailProperties.fromAddress()).thenReturn("info@autolensio.com");
        when(mailProperties.garageFromName()).thenReturn("Autolensio Гараж");
        when(mailProperties.replyTo()).thenReturn("support@autolensio.com");

        adapter.sendSync(new EmailMessage("to@example.com", "S", "<html><body><p>Здравейте</p></body></html>")
                .withCategory(EmailCategory.SERVICE)
                .withSender(EmailMessage.Sender.GARAGE)
                .withListUnsubscribe("https://api/unsub?token=t&list=service"));

        mime.saveChanges();
        assertEquals("<https://api/unsub?token=t&list=service>", mime.getHeader("List-Unsubscribe")[0]);
        assertEquals("List-Unsubscribe=One-Click", mime.getHeader("List-Unsubscribe-Post")[0]);
        assertEquals("support@autolensio.com", ((InternetAddress) mime.getReplyTo()[0]).getAddress());
        assertEquals("Autolensio Гараж", ((InternetAddress) mime.getFrom()[0]).getPersonal());
        java.io.ByteArrayOutputStream raw = new java.io.ByteArrayOutputStream();
        mime.writeTo(raw);
        String wire = raw.toString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(wire.contains("multipart/alternative"));
        assertTrue(wire.contains("text/plain"));
        assertTrue(wire.contains("text/html"));
    }

    @Test
    void transactionalMailCarriesNoUnsubscribeHeader() throws Exception {
        MimeMessage mime = blankMime();
        when(mailSender.createMimeMessage()).thenReturn(mime);
        when(mailProperties.fromAddress()).thenReturn("info@autolensio.com");
        when(mailProperties.fromName()).thenReturn("Autolensio");

        adapter.sendSync(new EmailMessage("to@example.com", "S", "<p>Body</p>"));

        assertNull(mime.getHeader("List-Unsubscribe"));
    }
}
