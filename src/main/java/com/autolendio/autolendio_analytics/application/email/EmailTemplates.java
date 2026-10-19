package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.email.EmailBrand.Footer;
import com.autolendio.autolendio_analytics.application.email.EmailContext.Utm;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static com.autolendio.autolendio_analytics.application.email.EmailBrand.button;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.callout;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.esc;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.h1;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.p;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.rawLink;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.small;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.strong;

/**
 * Account emails (verification, password) and the internal team alerts.
 *
 * <p>Voice: dealers and carriers are addressed with "Вие". Besides matching the app, the plural
 * participle is gender-neutral, which removes every "поискал/а"-style construction the old copy
 * needed. Every account email comes from a read inbox, so none of them says "don't reply".
 */
@Component
public class EmailTemplates {

    private static final DateTimeFormatter REGISTERED_AT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final String VERIFY_REASON = "Получавате този имейл, защото се регистрирахте в Autolensio.";

    private final EmailContext ctx;

    public EmailTemplates(EmailContext ctx) {
        this.ctx = ctx;
    }

    // ---------------------------------------------------------------- verification

    /**
     * Three variants of one email: a dealer who gave a storefront link at registration is told
     * their cars load the moment they confirm; a carrier is not told anything about cars.
     */
    public EmailMessage emailVerification(User user, String verificationLink) {
        String link = Utm.of("tx", "verify").content(variant(user)).appendTo(verificationLink);
        String host = storefrontHost(user.getPendingStorefrontUrl());
        String greeting = p("Здравейте, " + esc(firstName(user)) + "!");

        if (user.isCarrier()) {
            String company = user.getCompanyName() != null && !user.getCompanyName().isBlank()
                    ? " на " + strong(esc(user.getCompanyName()))
                    : "";
            return verificationMessage(user, "Потвърдете имейла си за Autolensio",
                    "Един клик и профилът на фирмата ви е активен. Линкът важи 24 ч.",
                    h1("Остава една стъпка") + greeting
                            + p("Потвърдете имейла си, за да активирате профила" + company
                            + ". След това можете да публикувате курсове."),
                    link, verificationLink);
        }
        if (host != null) {
            return verificationMessage(user, "Потвърдете имейла и заредете колите си",
                    "Щом потвърдите, зареждаме обявите ви от " + host + " в Гаража.",
                    EmailBrand.steps(List.of("Регистрация", "Потвърдете имейла", "Зареждаме колите ви"), 1)
                            + h1("Остава една стъпка") + greeting
                            + p("Потвърдете имейла си и веднага ще заредим колите ви от " + strong(esc(host))
                            + " в „Гараж“. За всяка ще видите дали е на пазарна цена и дали стои по-дълго от подобните обяви."),
                    link, verificationLink);
        }
        return verificationMessage(user, "Потвърдете имейла си за Autolensio",
                "Един клик и виждате за колко реално се продава всеки модел. Линкът важи 24 ч.",
                h1("Остава една стъпка") + greeting
                        + p("Потвърдете имейла си и влизате направо в профила си. Вътре ще видите на каква цена "
                        + "и за колко дни реално се продават колите, които ви интересуват."),
                link, verificationLink);
    }

    /**
     * Sent 24h and 72h after registration to accounts that never verified, each with a fresh
     * token. {@code reminderNumber} is 1 or 2; the second one says it is the last.
     */
    public EmailMessage verificationReminder(User user, String verificationLink, int reminderNumber) {
        String link = Utm.of("tx", "verify_reminder").content("r" + reminderNumber).appendTo(verificationLink);
        String host = user.isCarrier() ? null : storefrontHost(user.getPendingStorefrontUrl());
        String preheader = host != null
                ? "Колите ви от " + host + " чакат. Зареждаме ги след потвърждението."
                : "Регистрирахте се, но имейлът още не е потвърден. Новият линк важи 24 ч.";
        String storefrontLine = host != null
                ? p("Веднага след това ще заредим колите ви от " + strong(esc(host)) + " в „Гараж“.")
                : "";
        String body = h1("Профилът ви чака потвърждение")
                + p("Здравейте, " + esc(firstName(user)) + "!")
                + p("Регистрирахте се в Autolensio, но имейлът ви още не е потвърден. Ето нов линк — важи 24 часа.")
                + storefrontLine
                + button(link, "Потвърждавам имейла")
                + small("Бутонът не работи? Копирайте линка:<br>" + rawLink(verificationLink), 10)
                + small(reminderNumber >= 2
                        ? "Не искате профил? Игнорирайте този имейл — няма да ви пишем повече."
                        : "Не искате профил? Игнорирайте този имейл — след още един няма да ви пишем.", 24);
        String html = EmailBrand.page(ctx, "Профилът ви чака потвърждение", preheader, body,
                Footer.transactional(VERIFY_REASON));
        return new EmailMessage(user.getEmail().value(), "Профилът ви чака потвърждение", html);
    }

    private EmailMessage verificationMessage(User user, String subject, String preheader, String intro,
                                             String buttonLink, String rawVerificationLink) {
        String body = intro
                + button(buttonLink, "Потвърждавам имейла")
                + small("Линкът важи 24 часа. Ако изтече, влезте с имейла и паролата си — ще ви пратим нов.", 10)
                + small("Бутонът не работи? Копирайте линка:<br>" + rawLink(rawVerificationLink), 10)
                + small("Не сте се регистрирали? Изтрийте този имейл — без потвърждение профилът не се активира.", 24);
        String html = EmailBrand.page(ctx, "Потвърдете имейла си", preheader, body, Footer.transactional(VERIFY_REASON));
        return new EmailMessage(user.getEmail().value(), subject, html);
    }

    private static String variant(User user) {
        if (user.isCarrier()) {
            return "carrier";
        }
        return user.getPendingStorefrontUrl() != null ? "storefront" : "dealer";
    }

    // ---------------------------------------------------------------- password

    public EmailMessage passwordResetRequest(String toEmail, String firstName, String resetLink) {
        String body = h1("Нова парола")
                + p("Здравейте, " + esc(firstName) + "!")
                + p("Получихме заявка за нова парола за профила ви. Линкът важи 1 час и работи само веднъж.")
                + button(Utm.of("tx", "password_reset").appendTo(resetLink), "Задайте нова парола")
                + callout(EmailBrand.Tone.NEUTRAL,
                        "<strong>Не сте поискали нова парола?</strong> Не правете нищо — старата продължава да работи.")
                + small("Бутонът не работи? Копирайте линка:<br>" + rawLink(resetLink), 24);
        String html = EmailBrand.page(ctx, "Нова парола",
                "Линкът важи 1 час. Не сте го поискали? Просто игнорирайте имейла.", body,
                Footer.transactional("Получавате този имейл, защото някой поиска нова парола за профила ви в Autolensio."));
        return new EmailMessage(toEmail, "Нова парола за Autolensio", html);
    }

    /**
     * Security notice after a password change. Unlike the old copy it names the time and gives
     * the reader something to do if it was not them: reset the password and tell us — by reply,
     * which reaches the support inbox.
     */
    public EmailMessage passwordChanged(String toEmail, String firstName, Instant changedAt) {
        String when = EmailFormat.date(changedAt) + " в " + EmailFormat.time(changedAt) + EmailFormat.NBSP + "ч.";
        String body = h1("Паролата е сменена")
                + p("Здравейте, " + esc(firstName) + "!")
                + p("Паролата за профила ви беше сменена на " + when
                + " Ако сте били вие, всичко е наред — не е нужно да правите нищо.")
                + callout(EmailBrand.Tone.AMBER,
                        "<strong>Не сте били вие?</strong> Задайте нова парола веднага и ни отговорете на този имейл"
                                + " — ще проверим профила ви.")
                + button(ctx.app("/forgot-password", Utm.of("tx", "password_changed")), "Задайте нова парола");
        String html = EmailBrand.page(ctx, "Паролата е сменена",
                "Сменена на " + when + " Не сте били вие? Задайте нова веднага.", body,
                Footer.transactional("Получавате този имейл, защото паролата за профила ви в Autolensio беше сменена."));
        return new EmailMessage(toEmail, "Паролата ви за Autolensio е сменена", html);
    }

    // ---------------------------------------------------------------- internal team alerts

    /** Internal alert to the team — not sent to the registering user. */
    public EmailMessage newRegistrationAlert(String toEmail, User user) {
        String fullName = fullName(user);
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
            appendRow(rows, "Фирмена страница", user.getPendingStorefrontUrl());
        }
        appendRow(rows, "Държава", user.getCountry());
        appendRow(rows, "Регистриран на", REGISTERED_AT.format(user.getCreatedAt().atZone(EmailFormat.SOFIA)));
        appendRow(rows, "User ID", user.getId().value());

        String body = h1("Нова регистрация")
                + p("Нов потребител създаде профил в платформата. Имейлът все още не е потвърден.")
                + table(rows);
        String html = EmailBrand.page(ctx, "Нова регистрация", fullName + " · " + user.getEmail().value(), body,
                Footer.transactional("Вътрешно известие за екипа на Autolensio."));
        return new EmailMessage(toEmail,
                "Нова регистрация: " + fullName + " (" + user.getEmail().value() + ")", html);
    }

    /**
     * Internal alert when a dealer's storefront import finishes or fails — the moment a pilot
     * dealer either sees their cars or hits a wall, and worth a phone call either way.
     */
    public EmailMessage importAlert(String toEmail, User user, String storefrontUrl, boolean succeeded,
                                    int listings, String error) {
        String fullName = fullName(user);
        StringBuilder rows = new StringBuilder();
        appendRow(rows, "Дилър", fullName);
        appendRow(rows, "Имейл", user.getEmail().value());
        appendRow(rows, "Телефон", user.getPhone());
        appendRow(rows, "Фирмена страница", storefrontUrl);
        appendRow(rows, "Резултат", succeeded ? "Успешен" : "Неуспешен");
        appendRow(rows, "Обяви", succeeded ? String.valueOf(listings) : "—");
        if (!succeeded) {
            appendRow(rows, "Грешка", error);
        }
        String subject = succeeded
                ? "Импорт: " + fullName + " — " + listings + " коли"
                : "Импорт неуспешен: " + fullName;
        String body = h1(succeeded ? "Импортът приключи" : "Импортът не успя") + table(rows);
        String html = EmailBrand.page(ctx, subject, subject, body,
                Footer.transactional("Вътрешно известие за екипа на Autolensio."));
        return new EmailMessage(toEmail, subject, html);
    }

    // ---------------------------------------------------------------- helpers

    /** "https://superauto.mobile.bg" → "superauto.mobile.bg"; null when there is no link. */
    static String storefrontHost(String storefrontUrl) {
        if (storefrontUrl == null || storefrontUrl.isBlank()) {
            return null;
        }
        return storefrontUrl.replaceFirst("^https?://", "").replaceAll("/+$", "");
    }

    private static String firstName(User user) {
        return user.getFirstName() == null ? "" : user.getFirstName().trim();
    }

    private static String fullName(User user) {
        return ((user.getFirstName() == null ? "" : user.getFirstName()) + " "
                + (user.getLastName() == null ? "" : user.getLastName())).trim();
    }

    private static String table(StringBuilder rows) {
        return "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" class=\"tile\" "
                + "style=\"background:" + EmailBrand.TILE + ";border:1px solid " + EmailBrand.BORDER
                + ";border-radius:10px;margin:0 0 20px;\">" + rows + "</table>\n";
    }

    private static void appendRow(StringBuilder rows, String label, String value) {
        rows.append("""
                <tr>
                  <td class="t-muted rule" style="padding:10px 14px;border-bottom:1px solid %s;color:%s;font-size:13px;width:40%%;">%s</td>
                  <td class="t-ink rule" style="padding:10px 14px;border-bottom:1px solid %s;color:%s;font-size:14px;word-break:break-all;">%s</td>
                </tr>
                """.formatted(
                EmailBrand.BORDER, EmailBrand.MUTED, esc(label),
                EmailBrand.BORDER, EmailBrand.INK, esc(value == null || value.isBlank() ? "—" : value)));
    }
}
