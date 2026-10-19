package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.dto.bestseller.FastestMoverStory;
import com.autolendio.autolendio_analytics.application.dto.bestseller.LongStayerStory;
import com.autolendio.autolendio_analytics.application.email.EmailBrand.Footer;
import com.autolendio.autolendio_analytics.application.email.EmailContext.Utm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.util.Optional;

import static com.autolendio.autolendio_analytics.application.email.EmailBrand.button;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.callout;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.esc;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.eyebrow;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.h1;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.h2;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.p;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.secondaryLink;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.strong;

/**
 * Builds the monthly market-movers campaign: the fastest-selling generation of the month next to
 * the one with the largest share of stale listings, closing on the dealer's own garage. The
 * output is persisted as a DRAFT {@link CampaignContent} and later sent through the admin email
 * dispatcher, which resolves the {@code {{firstName}}} and {@value EmailBrand#UNSUBSCRIBE_TOKEN}
 * placeholders per recipient.
 *
 * <p>Every number has to survive a dealer checking it: days are medians, the long-stayer is
 * stated as "N of M listings", and nothing compares one model's typical figure with another
 * model's extreme one (the old closing line did exactly that).
 */
@Component
public class BestSellerEmailTemplates {

    private static final String[] BG_MONTHS = {
            "януари", "февруари", "март", "април", "май", "юни",
            "юли", "август", "септември", "октомври", "ноември", "декември"
    };

    public record CampaignContent(String subject, String html) {
    }

    private final EmailContext ctx;
    private final int staleDaysThreshold;
    private final String signatureName;

    public BestSellerEmailTemplates(
            EmailContext ctx,
            @Value("${analytics.market-movers.stale-days-threshold:90}") int staleDaysThreshold,
            @Value("${app.mail.signature-name:Екипът на Autolensio}") String signatureName) {
        this.ctx = ctx;
        this.staleDaysThreshold = staleDaysThreshold;
        this.signatureName = signatureName;
    }

    public CampaignContent render(String period, Optional<FastestMoverStory> fastest, Optional<LongStayerStory> stayer) {
        YearMonth month = YearMonth.parse(period);
        String monthName = BG_MONTHS[month.getMonthValue() - 1];
        Utm utm = Utm.of("mkt", "market_movers_" + period);

        StringBuilder body = new StringBuilder()
                .append(eyebrow("Месечен преглед · " + monthName + " " + month.getYear()))
                .append(h1("Пазарът през " + monthName))
                .append(p("Здравейте, {{firstName|колега}}!", 20));

        if (fastest.isEmpty() && stayer.isEmpty()) {
            body.append(p("Този месец няма модел с достатъчно продажби, за да го посочим с име. Ще пишем пак следващия месец."));
        }
        fastest.ifPresent(story -> body.append(fastestMover(story, utm)));
        stayer.ifPresent(story -> body.append(longStayer(story)));

        body.append(callout(EmailBrand.Tone.NEUTRAL, "<strong>А вашите коли?</strong> Гаражът показва за всяка дали е "
                        + "на пазарна цена и дали стои по-дълго от конкуренцията."))
                .append(button(ctx.app("/garage", utm.content("garage")), "Вижте колите си"))
                .append(p("Поздрави,<br>" + esc(signatureName), 24));

        String html = EmailBrand.page(ctx, "Пазарът през " + monthName, preheader(fastest, stayer), body.toString(),
                Footer.marketing("Получавате този преглед, защото сте се абонирали за пазарни новини от Autolensio. "
                        + "Отговорете — четем всичко."));
        return new CampaignContent("Какво се продаде най-бързо през " + monthName, html);
    }

    private String fastestMover(FastestMoverStory story, Utm utm) {
        String price = story.priceMedian() != null
                ? ", на цена около " + EmailFormat.eur(story.priceMedian())
                : "";
        StringBuilder html = new StringBuilder()
                .append(h2("Най-бързо продавана"))
                .append(p(strong(label(story.make(), story.model(), story.generation()))
                        + " — обикновено <strong>" + EmailFormat.days(story.medianDaysToSell())
                        + "</strong> от обявата до продажбата" + price + " (по " + story.soldCount() + " продажби).", 10));
        if (story.nearMedianDays() != null && story.aboveMedianDays() != null
                && story.aboveMedianDays() > story.nearMedianDays()) {
            html.append(callout(EmailBrand.Tone.NEUTRAL, "Обявените около тази цена тръгват за ~"
                    + EmailFormat.days(story.nearMedianDays()) + ", по-скъпите — за ~"
                    + EmailFormat.days(story.aboveMedianDays()) + "."));
        }
        if (story.generation() != null && !story.generation().isBlank()) {
            String path = "/analytics/" + EmailContext.pathSegment(story.make()) + "/"
                    + EmailContext.pathSegment(story.model()) + "/" + EmailContext.pathSegment(story.generation());
            html.append(secondaryLink(ctx.app(path, utm.content("fastest")), "Вижте модела →"));
        }
        return html.toString();
    }

    private String longStayer(LongStayerStory story) {
        String gap = story.priceGapPct() != null && story.priceGapPct() > 0
                ? " Застоялите са средно с " + story.priceGapPct() + "% по-скъпи от останалите."
                : "";
        return h2("Най-много застояли")
                + p(strong(label(story.make(), story.model(), story.generation())) + " — " + story.staleCount()
                + " от " + story.activeCount() + " обяви (" + story.stalePct() + "%) стоят над "
                + EmailFormat.days(staleDaysThreshold) + "." + gap, 20);
    }

    private String preheader(Optional<FastestMoverStory> fastest, Optional<LongStayerStory> stayer) {
        StringBuilder text = new StringBuilder();
        fastest.ifPresent(story -> text.append(story.model()).append(" тръгва за ")
                .append(EmailFormat.days(story.medianDaysToSell())).append(". "));
        stayer.ifPresent(story -> text.append("При ").append(story.model()).append(" ").append(story.stalePct())
                .append("% от обявите стоят над ").append(EmailFormat.days(staleDaysThreshold)).append("."));
        return text.isEmpty() ? "Какво се продава бързо и какво стои на пазара." : text.toString().trim();
    }

    private static String label(String make, String model, String generation) {
        String suffix = generation == null || generation.isBlank() ? "" : " (" + esc(generation) + ")";
        return esc(make) + " " + esc(model) + suffix;
    }
}
