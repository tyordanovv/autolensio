package com.autolendio.autolendio_analytics.adapter.out.email;

import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.infrastructure.mail.MailProperties;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Every message goes out as multipart/alternative (text + HTML) with a Reply-To, and SERVICE /
 * MARKETING mail additionally carries RFC 8058 one-click unsubscribe headers, which Gmail and
 * Yahoo require of bulk senders.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SmtpEmailAdapter implements EmailNotificationPort {

    private final JavaMailSender mailSender;
    private final MailProperties mailProperties;

    @Async
    @Override
    public void send(EmailMessage message) {
        sendSync(message);
    }

    @Override
    public void sendSync(EmailMessage message) {
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
            applySender(helper, message.sender());
            helper.setTo(message.to());
            helper.setSubject(message.subject());
            String text = message.textBody() != null ? message.textBody() : HtmlToText.convert(message.htmlBody());
            helper.setText(text, message.htmlBody());
            if (message.listUnsubscribeUrl() != null) {
                mime.setHeader("List-Unsubscribe", "<" + message.listUnsubscribeUrl() + ">");
                mime.setHeader("List-Unsubscribe-Post", "List-Unsubscribe=One-Click");
            }
            mailSender.send(mime);
            log.info("Email sent to {}: {}", message.to(), message.subject());
        } catch (Exception e) {
            log.error("Failed to send email to {}: {}", message.to(), e.getMessage(), e);
            throw new RuntimeException("Email delivery failed", e);
        }
    }

    private void applySender(MimeMessageHelper helper, EmailMessage.Sender sender) throws Exception {
        EmailMessage.Sender resolved = sender != null ? sender : EmailMessage.Sender.DEFAULT;
        String replyTo = mailProperties.replyTo();
        switch (resolved) {
            case DEFAULT -> helper.setFrom(mailProperties.fromAddress(), mailProperties.fromName());
            case GARAGE -> helper.setFrom(mailProperties.fromAddress(),
                    orDefault(mailProperties.garageFromName(), mailProperties.fromName()));
            case PERSONAL -> {
                String address = orDefault(mailProperties.personalFromAddress(), mailProperties.fromAddress());
                helper.setFrom(address, orDefault(mailProperties.personalFromName(), mailProperties.fromName()));
                // A personal note invites a reply to that person, not to the shared support inbox.
                if (!isBlank(mailProperties.personalFromAddress())) {
                    replyTo = mailProperties.personalFromAddress();
                }
            }
        }
        if (!isBlank(replyTo)) {
            helper.setReplyTo(replyTo);
        }
    }

    private static String orDefault(String value, String fallback) {
        return isBlank(value) ? fallback : value;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
