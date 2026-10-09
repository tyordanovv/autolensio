package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import static com.autolendio.autolendio_analytics.application.email.EmailBrand.esc;

@Component
public class EmailTemplates {

    private static final ZoneId SOFIA = ZoneId.of("Europe/Sofia");
    private static final DateTimeFormatter REGISTERED_AT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final String logoUrl;

    public EmailTemplates(@Value("${app.mail.logo-url:}") String logoUrl) {
        this.logoUrl = logoUrl;
    }

    public EmailMessage emailVerification(String toEmail, String firstName, String verificationLink) {
        return new EmailMessage(toEmail, "Потвърди имейл адреса си в Autolensio", buildEmailVerificationHtml(firstName, verificationLink));
    }

    /** Internal alert to the team — not sent to the registering user. */
    public EmailMessage newRegistrationAlert(String toEmail, User user) {
        String fullName = (user.getFirstName() + " " + user.getLastName()).trim();
        return new EmailMessage(
                toEmail,
                "Нова регистрация: " + fullName + " (" + user.getEmail().value() + ")",
                buildNewRegistrationAlertHtml(user, fullName));
    }

    public EmailMessage passwordResetRequest(String toEmail, String firstName, String resetLink) {
        return new EmailMessage(toEmail, "Смени паролата си в Autolensio", buildPasswordResetRequestHtml(firstName, resetLink));
    }

    public EmailMessage passwordChanged(String toEmail, String firstName) {
        return new EmailMessage(toEmail, "Паролата ти беше сменена", buildPasswordChangedHtml(firstName));
    }

    private String buildEmailVerificationHtml(String firstName, String verificationLink) {
        return EmailBrand.documentOpen("Потвърждение на имейл")
                + EmailBrand.header(logoUrl)
                + """
                <tr>
                  <td style="padding:40px;">
                    <h2 style="margin:0 0 16px;color:%s;font-size:20px;font-weight:600;">Потвърди имейл адреса си</h2>
                    <p style="margin:0 0 16px;color:%s;font-size:15px;line-height:1.6;">Здравей, %s,</p>
                    <p style="margin:0 0 24px;color:%s;font-size:15px;line-height:1.6;">
                      Благодарим ти за регистрацията в Autolensio! Натисни бутона по-долу, за да потвърдиш имейл адреса си и да активираш профила си.
                      Линкът е валиден <strong>24 часа</strong>.
                    </p>
                """.formatted(EmailBrand.INK, EmailBrand.BODY_TEXT, esc(firstName), EmailBrand.BODY_TEXT)
                + EmailBrand.button(verificationLink, "Потвърди имейла")
                + """
                    <p style="margin:24px 0 24px;color:%s;font-size:13px;line-height:1.6;">
                      Ако бутонът не работи, копирай и постави този линк в браузъра си:<br/>
                      <a href="%s" style="color:%s;word-break:break-all;">%s</a>
                    </p>
                    <p style="margin:0;color:%s;font-size:13px;line-height:1.6;">
                      Ако не си създавал/а профил в Autolensio, можеш спокойно да игнорираш този имейл.
                    </p>
                  </td>
                </tr>
                """.formatted(EmailBrand.MUTED_TEXT, verificationLink, EmailBrand.BLUE, verificationLink, EmailBrand.MUTED_TEXT)
                + EmailBrand.footer(null)
                + EmailBrand.documentClose();
    }

    private String buildPasswordResetRequestHtml(String firstName, String resetLink) {
        return EmailBrand.documentOpen("Смяна на парола")
                + EmailBrand.header(logoUrl)
                + """
                <tr>
                  <td style="padding:40px;">
                    <h2 style="margin:0 0 16px;color:%s;font-size:20px;font-weight:600;">Смяна на парола</h2>
                    <p style="margin:0 0 16px;color:%s;font-size:15px;line-height:1.6;">Здравей, %s,</p>
                    <p style="margin:0 0 24px;color:%s;font-size:15px;line-height:1.6;">
                      Получихме заявка за смяна на паролата ти. Натисни бутона по-долу, за да избереш нова.
                      Линкът е валиден <strong>1 час</strong>.
                    </p>
                """.formatted(EmailBrand.INK, EmailBrand.BODY_TEXT, esc(firstName), EmailBrand.BODY_TEXT)
                + EmailBrand.button(resetLink, "Смени паролата")
                + """
                    <p style="margin:24px 0 24px;color:%s;font-size:13px;line-height:1.6;">
                      Ако бутонът не работи, копирай и постави този линк в браузъра си:<br/>
                      <a href="%s" style="color:%s;word-break:break-all;">%s</a>
                    </p>
                """.formatted(EmailBrand.MUTED_TEXT, resetLink, EmailBrand.BLUE, resetLink)
                + EmailBrand.caution("""
                        <strong>Не си поискал/а това?</strong><br/>
                        Ако не си поискал/а смяна на паролата, можеш спокойно да игнорираш този имейл. Паролата ти няма да бъде сменена.
                        """)
                + """
                    <p style="margin:0;color:%s;font-size:13px;line-height:1.6;">
                      Това е автоматично съобщение от Autolensio. Моля, не отговаряй на този имейл.
                    </p>
                  </td>
                </tr>
                """.formatted(EmailBrand.MUTED_TEXT)
                + EmailBrand.footer(null)
                + EmailBrand.documentClose();
    }

    private String buildPasswordChangedHtml(String firstName) {
        return EmailBrand.documentOpen("Паролата беше сменена")
                + EmailBrand.header(logoUrl)
                + """
                <tr>
                  <td style="padding:40px;">
                    <h2 style="margin:0 0 16px;color:%s;font-size:20px;font-weight:600;">Паролата беше сменена</h2>
                    <p style="margin:0 0 24px;color:%s;font-size:15px;line-height:1.6;">Здравей, %s,</p>
                    <p style="margin:0 0 24px;color:%s;font-size:15px;line-height:1.6;">
                      Паролата ти беше успешно сменена. Ако ти си направил/а тази промяна, не е необходимо да предприемаш допълнителни действия.
                    </p>
                """.formatted(EmailBrand.INK, EmailBrand.BODY_TEXT, esc(firstName), EmailBrand.BODY_TEXT)
                + EmailBrand.caution("""
                        <strong>Не си правил/а тази промяна?</strong><br/>
                        Ако не си сменял/а паролата си, моля свържи се незабавно с нашия екип за поддръжка, тъй като профилът ти може да е компрометиран.
                        """)
                + """
                    <p style="margin:0;color:%s;font-size:13px;line-height:1.6;">
                      Това е автоматично съобщение от Autolensio. Моля, не отговаряй на този имейл.
                    </p>
                  </td>
                </tr>
                """.formatted(EmailBrand.MUTED_TEXT)
                + EmailBrand.footer(null)
                + EmailBrand.documentClose();
    }

    private String buildNewRegistrationAlertHtml(User user, String fullName) {
        StringBuilder rows = new StringBuilder();
        appendRow(rows, "Име", fullName);
        appendRow(rows, "Имейл", user.getEmail().value());
        appendRow(rows, "Телефон", user.getPhone());
        appendRow(rows, "Тип профил", user.isCarrier() ? "Превозвач" : "Автокъща");
        if (user.isCarrier()) {
            appendRow(rows, "Фирма", user.getCompanyName());
            appendRow(rows, "Град", user.getCompanyCity());
            appendRow(rows, "ЕИК", user.getCompanyEik());
        } else {
            appendRow(rows, "Официален дилър", user.isOfficialDealer() ? "Да" : "Не");
            if (user.isOfficialDealer()) {
                appendRow(rows, "Автокъща", user.getDealershipName());
                appendRow(rows, "Град", user.getDealershipCity());
            }
        }
        appendRow(rows, "Държава", user.getCountry());
        appendRow(rows, "Регистриран на", user.getCreatedAt().atZone(SOFIA).format(REGISTERED_AT));
        appendRow(rows, "User ID", user.getId().value());

        return EmailBrand.documentOpen("Нова регистрация")
                + EmailBrand.header(logoUrl)
                + """
                <tr>
                  <td style="padding:40px;">
                    <h2 style="margin:0 0 16px;color:%s;font-size:20px;font-weight:600;">Нова регистрация</h2>
                    <p style="margin:0 0 24px;color:%s;font-size:15px;line-height:1.6;">
                      Нов потребител създаде профил в платформата. Имейлът все още не е потвърден.
                    </p>
                    <table width="100%%" cellpadding="0" cellspacing="0" style="border:1px solid %s;border-radius:10px;border-collapse:separate;overflow:hidden;">
                      %s
                    </table>
                  </td>
                </tr>
                """.formatted(EmailBrand.INK, EmailBrand.BODY_TEXT, EmailBrand.BORDER, rows)
                + EmailBrand.footer(null)
                + EmailBrand.documentClose();
    }

    private static void appendRow(StringBuilder rows, String label, String value) {
        rows.append("""
                <tr>
                  <td style="padding:12px 16px;background-color:%s;border-bottom:1px solid %s;color:%s;font-size:13px;width:40%%;">%s</td>
                  <td style="padding:12px 16px;border-bottom:1px solid %s;color:%s;font-size:14px;">%s</td>
                </tr>
                """.formatted(
                EmailBrand.SURFACE, EmailBrand.BORDER, EmailBrand.MUTED_TEXT, esc(label),
                EmailBrand.BORDER, EmailBrand.INK, esc(value == null || value.isBlank() ? "—" : value)));
    }
}
