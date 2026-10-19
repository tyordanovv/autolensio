package com.autolendio.autolendio_analytics.infrastructure.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param garageFromName      display name for garage/import notifications (same address as {@code fromAddress})
 * @param replyTo             where replies land — every email invites a reply, so this must be a read inbox
 * @param personalFromAddress mailbox of the person signing the personal notes; blank falls back to
 *                            {@code fromAddress} (the SMTP account must be allowed to send as it)
 * @param personalFromName    display name for the personal notes, e.g. "Тихомир от Autolensio"
 */
@ConfigurationProperties(prefix = "app.mail")
public record MailProperties(
        String fromAddress,
        String fromName,
        String garageFromName,
        String replyTo,
        String personalFromAddress,
        String personalFromName
) {
}
