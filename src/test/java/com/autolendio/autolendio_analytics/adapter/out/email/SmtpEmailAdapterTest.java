package com.autolendio.autolendio_analytics.adapter.out.email;

import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.infrastructure.mail.MailProperties;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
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
}
