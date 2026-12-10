package com.autolendio.autolendio_analytics.domain.model.system;

/**
 * One outbound email.
 *
 * @param textBody           plain-text alternative; null lets the sender derive one from the HTML
 * @param sender             which of the configured identities it goes out as
 * @param listUnsubscribeUrl one-click unsubscribe endpoint for the {@code List-Unsubscribe} header;
 *                           only ever set on SERVICE and MARKETING mail
 */
public record EmailMessage(
        String to,
        String subject,
        String htmlBody,
        String textBody,
        EmailCategory category,
        Sender sender,
        String listUnsubscribeUrl
) {

    /** A transactional message from the default identity — what every account email is. */
    public EmailMessage(String to, String subject, String htmlBody) {
        this(to, subject, htmlBody, null, EmailCategory.TRANSACTIONAL, Sender.DEFAULT, null);
    }

    public EmailMessage withCategory(EmailCategory newCategory) {
        return new EmailMessage(to, subject, htmlBody, textBody, newCategory, sender, listUnsubscribeUrl);
    }

    public EmailMessage withSender(Sender newSender) {
        return new EmailMessage(to, subject, htmlBody, textBody, category, newSender, listUnsubscribeUrl);
    }

    public EmailMessage withListUnsubscribe(String url) {
        return new EmailMessage(to, subject, htmlBody, textBody, category, sender, url);
    }

    public EmailMessage withHtmlBody(String newHtmlBody) {
        return new EmailMessage(to, subject, newHtmlBody, textBody, category, sender, listUnsubscribeUrl);
    }

    /**
     * The identity a message is sent as. Resolved to an address and display name by the mail
     * adapter, so the domain never carries configuration.
     */
    public enum Sender {
        /** "Autolensio" from the shared inbox. */
        DEFAULT,
        /** "Autolensio Гараж" — garage and import notifications, so dealers can filter them. */
        GARAGE,
        /** A named person on the team, from their own mailbox when one is configured. */
        PERSONAL
    }
}
