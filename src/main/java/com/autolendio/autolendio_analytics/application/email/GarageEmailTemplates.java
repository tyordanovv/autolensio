package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.email.EmailBrand.CarRow;
import com.autolendio.autolendio_analytics.application.email.EmailBrand.Footer;
import com.autolendio.autolendio_analytics.application.email.EmailBrand.Kpi;
import com.autolendio.autolendio_analytics.application.email.EmailBrand.Tone;
import com.autolendio.autolendio_analytics.application.email.EmailContext.Utm;
import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

import static com.autolendio.autolendio_analytics.application.email.EmailBrand.button;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.esc;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.h1;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.p;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.personalParagraph;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.small;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.strong;

/**
 * Dealer onboarding and garage emails: the storefront import outcome and the two nudges for
 * dealers who never connected one. Only renders — which car is worth showing, and whether a
 * message should go out at all, is decided by the lifecycle services.
 */
@Component
public class GarageEmailTemplates {

    private static final String IMPORT_REASON = "Получавате този имейл, защото поискахте да заредим обявите ви от mobile.bg.";
    private static final String NUDGE_REASON = "Получавате това, защото профилът ви още не е свързан с mobile.bg. "
            + "Отговорете — четем всичко.";

    private final EmailContext ctx;
    private final String signatureName;

    public GarageEmailTemplates(
            EmailContext ctx,
            @Value("${app.mail.signature-name:Екипът на Autolensio}") String signatureName) {
        this.ctx = ctx;
        this.signatureName = signatureName;
    }

    /**
     * A car worth pointing at, already phrased: {@code verdict} is the bold call ("Застояла ·
     * 118 дни"), {@code why} the short reason after it, {@code facts} the price line.
     */
    public record CarHighlight(String title, String verdict, String why, String facts, boolean warning, String garageKey) {
    }

    /**
     * @param cars           live imported cars now in the garage
     * @param atMarket       cars within the normal haggling range of the band
     * @param overpriced     cars well over the band
     * @param longStayers    cars SLOW or STUCK against live competition
     * @param needAttention  distinct cars that are STUCK, OVERPRICED or UNDERPRICED
     * @param highlight      the one car to show; null when nothing needs attention
     * @param reserved       reserved ("капарирани") listings recorded as sold during the import
     * @param incompleteScan part of the storefront failed to load
     */
    public record ImportDone(String storefrontUrl, int cars, int atMarket, int overpriced, int longStayers,
                             int needAttention, CarHighlight highlight, int reserved, boolean incompleteScan) {
    }

    public EmailMessage importDone(String to, ImportDone data) {
        Utm utm = Utm.of("tx", "import_done");
        String subject = data.cars() == 1
                ? "1 кола е в Гаража ви"
                : data.needAttention() > 0
                ? data.cars() + " коли са в Гаража. " + data.needAttention() + " искат внимание"
                : data.cars() + " коли са в Гаража ви";
        StringBuilder body = new StringBuilder()
                .append(h1("Готово — колите ви са в Гаража"))
                .append(p("Заредихме " + strong(data.cars() + (data.cars() == 1 ? " обява" : " обяви")) + " от "
                        + esc(EmailTemplates.storefrontHost(data.storefrontUrl())) + ".", 18))
                .append(EmailBrand.kpis(List.of(
                        new Kpi("Пазарна цена", String.valueOf(data.atMarket()), false),
                        new Kpi("Над пазара", String.valueOf(data.overpriced()), false),
                        new Kpi("Стоят дълго", String.valueOf(data.longStayers()), data.longStayers() > 0))));
        if (data.highlight() != null) {
            body.append(EmailBrand.carRows(List.of(row(data.highlight(), utm))));
        }
        StringBuilder notes = new StringBuilder();
        if (data.reserved() > 0) {
            notes.append(data.reserved()).append(data.reserved() == 1 ? " капарирана отбелязахме като продадена. "
                    : " капарирани отбелязахме като продадени. ");
        }
        if (data.incompleteScan()) {
            notes.append("Част от страницата не се отвори — ще опитаме пак тази нощ. ");
        }
        notes.append("Отсега обновяваме колите ви всяка нощ — не е нужно да ги внасяте пак.");
        body.append(small(notes.toString(), 18))
                .append(button(ctx.app("/garage", utm), "Отворете Гаража"));

        String html = EmailBrand.page(ctx, "Колите ви са в Гаража",
                "Вижте коя е на пазарна цена и коя стои по-дълго от подобните обяви.", body.toString(),
                Footer.transactional(IMPORT_REASON));
        return new EmailMessage(to, subject, html).withSender(EmailMessage.Sender.GARAGE);
    }

    public EmailMessage importFailed(String to, String storefrontUrl) {
        String host = EmailTemplates.storefrontHost(storefrontUrl);
        String body = h1("Не успяхме да заредим колите ви")
                + p("Опитахме да заредим обявите от " + strong(esc(host)) + ", но не успяхме. Най-често адресът е "
                + "непълен или страницата временно не отговаря.")
                + button(ctx.app("/garage?import=1", Utm.of("tx", "import_failed")), "Опитайте отново")
                + small("Или ни отговорете с линка — ще го направим вместо вас.", 24);
        String html = EmailBrand.page(ctx, "Не успяхме да заредим колите ви",
                "Най-често адресът е непълен. Проверете го и опитайте пак.", body, Footer.transactional(IMPORT_REASON));
        return new EmailMessage(to, "Не успяхме да заредим колите ви", html).withSender(EmailMessage.Sender.GARAGE);
    }

    /**
     * First nudge, a day after verification, for a dealer with no storefront and no cars. The
     * example card is HTML rather than an image: abv.bg and mail.bg block images by default.
     */
    public EmailMessage storefrontNudge(String to, String firstName) {
        Utm utm = Utm.of("service", "storefront_nudge").content("n1");
        String example = """
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" class="tile" style="background:%1$s;border:1px solid %2$s;border-radius:12px;margin:0 0 20px;"><tr><td style="padding:14px 16px;">
                <p class="t-muted" style="margin:0 0 6px;font-size:12px;line-height:16px;font-weight:700;letter-spacing:.4px;text-transform:uppercase;color:%3$s;">Пример от Гаража</p>
                <p class="t-ink" style="margin:0;font-size:16px;line-height:22px;font-weight:600;color:%4$s;">BMW 320d · 2019 · %5$s</p>
                <p class="t-amber" style="margin:4px 0 0;font-size:15px;line-height:21px;color:%6$s;"><strong>Застояла · %7$s</strong> <span class="t-body" style="color:%8$s;">— по-дълго от 9 от 10 подобни</span></p>
                <p class="t-body" style="margin:2px 0 0;font-size:14px;line-height:20px;color:%8$s;">Цена %9$s · пазар %10$s (+10%%)</p>
                </td></tr></table>
                """.formatted(EmailBrand.TILE, EmailBrand.BORDER, EmailBrand.MUTED, EmailBrand.INK, EmailFormat.km(142000),
                EmailBrand.AMBER_TEXT, EmailFormat.days(118), EmailBrand.BODY, EmailFormat.eur(27900), EmailFormat.eur(25400));
        String body = h1("Как стоят колите ви спрямо пазара?")
                + p("Здравейте, " + esc(firstName) + "!", 12)
                + p("Поставете адреса на фирмената си страница в mobile.bg (напр. <strong>superauto.mobile.bg</strong>) "
                + "и ще заредим всичките ви обяви. За всяка кола ще видите:", 10)
                + EmailBrand.checklist(List.of("дали е на пазарна цена", "дали стои по-дълго от подобните обяви",
                "за колко дни се продават такива коли"))
                + example
                + p("Нужен е само линкът. После обновяваме колите сами, всяка нощ.", 8)
                + button(ctx.app("/garage?import=1", utm), "Свържете обявите си")
                + small("Нямате фирмена страница? Добавете колите ръчно в „Гараж“.", 24);
        String html = EmailBrand.page(ctx, "Свържете обявите си",
                "Поставете линка към автокъщата си в mobile.bg. Останалото е наша работа.", body,
                Footer.service(NUDGE_REASON, "Без напомняния за настройка"));
        return new EmailMessage(to, "Как стоят колите ви спрямо пазара?", html).withCategory(EmailCategory.SERVICE);
    }

    /**
     * Second nudge, a few days later, written as a personal note whose call to action is a
     * reply. Only worth sending while someone actually answers those replies within a day and
     * can run the import on the dealer's behalf (the admin import endpoint).
     */
    public EmailMessage founderNudge(String to, String firstName) {
        String body = personalParagraph("Здравейте, " + esc(firstName) + "!")
                + personalParagraph("Видях, че още не сте свързали обявите си от mobile.bg. Ако ми изпратите линка към "
                + "фирмената си страница в отговор на този имейл, ще я свържа вместо вас — после колите ви ще се "
                + "обновяват сами всяка нощ.")
                + personalParagraph("Поздрави,<br>" + esc(signatureName))
                + personalParagraph("<span style=\"font-size:15px;\">Или го направете сами → "
                + "<a href=\"" + esc(ctx.app("/garage?import=1", Utm.of("service", "storefront_nudge").content("n2")))
                + "\" style=\"color:" + EmailBrand.LINK + ";\">Гараж в Autolensio</a></span>");
        String html = EmailBrand.personalPage(ctx,
                "Пратете ми линка към страницата си в mobile.bg и ще я свържа вместо вас.", body,
                Footer.service(NUDGE_REASON, "Без такива имейли"));
        return new EmailMessage(to, "Да ви помогна ли с Гаража?", html)
                .withCategory(EmailCategory.SERVICE)
                .withSender(EmailMessage.Sender.PERSONAL);
    }

    private CarRow row(CarHighlight car, Utm utm) {
        return new CarRow(esc(car.title()), car.verdict(), car.why(), car.facts(),
                car.warning() ? Tone.AMBER : Tone.TEAL,
                ctx.app("/garage?car=" + car.garageKey(), utm.content("car")));
    }
}
