package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.dto.comparables.MarketPriceBand;
import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerReportData;
import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerValuationCommand;
import com.autolendio.autolendio_analytics.application.email.EmailBrand.Footer;
import com.autolendio.autolendio_analytics.application.email.EmailContext.Utm;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;

import static com.autolendio.autolendio_analytics.application.email.EmailBrand.button;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.callout;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.esc;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.h1;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.muted;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.p;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.secondaryLink;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.subline;

/**
 * Builds the consumer market-report emails. Sellers and buyers get the same numbers
 * with intent-specific framing (a p75 price is "with more patience" to a seller and
 * "overpaying" to a buyer). The inputs are raw form values typed by anonymous visitors,
 * so every dynamic string goes through {@link EmailBrand#esc(String)}.
 *
 * <p>The service decides everything statistical ({@link ConsumerReportData}: which ladder
 * rung, which price band, from what source); this class only renders. All the caveats a
 * report can need — where the band came from, how far the search widened, how many cars it
 * rests on — live in one "Как изчислихме" block of at most two sentences, and uncertainty is
 * shown at the number itself (a rounded "~" price tagged "ориентировъчно") instead of in
 * stacked warning boxes. Consumers are addressed with "ти", unlike dealers.
 */
@Component
public class ConsumerReportEmailTemplates {

    private static final Map<String, String> FUEL_LABELS = Map.of(
            "petrol", "Бензин",
            "diesel", "Дизел",
            "lpg", "Газ",
            "electric", "Електрическа",
            "hybrid", "Хибрид");

    private static final String FOOTER_REASON = "Получаваш този имейл, защото поиска оценка на autolensio.com. "
            + "Няма да ти пишем повече, освен ако не поискаш. Въпрос? Отговори на този имейл.";

    enum Intent { SELL, BUY }

    private final EmailContext ctx;

    public ConsumerReportEmailTemplates(EmailContext ctx) {
        this.ctx = ctx;
    }

    public EmailMessage sellValuationReport(ConsumerValuationCommand car, ConsumerReportData data) {
        return build(car, data, Intent.SELL, Instant.now());
    }

    public EmailMessage buyValuationReport(ConsumerValuationCommand car, ConsumerReportData data) {
        return build(car, data, Intent.BUY, Instant.now());
    }

    EmailMessage build(ConsumerValuationCommand car, ConsumerReportData data, Intent intent, Instant asOf) {
        String carName = car.make() + " " + car.model();
        Utm utm = Utm.of("consumer", intent == Intent.SELL ? "consumer_report_sell" : "consumer_report_buy");
        MarketPriceBand band = data.band();
        Days days = Days.of(data.sliceStats(), data.modelStats());

        String heading = h1(esc(carName) + " " + muted("(" + esc(car.generation()) + ")")) + subline(carDetails(car));
        String subject;
        String preheader;
        String body;

        if (band == null) {
            subject = carName + ": още нямаме достатъчно данни";
            preheader = "Предпочитаме да не гадаем. Опитай пак след месец — следим пазара всеки ден.";
            body = heading
                    + p("Скоро са продадени твърде малко " + esc(carName) + " (" + esc(car.generation())
                    + "), за да ти дадем цена, на която да разчиташ. Предпочитаме да не гадаем. "
                    + "Опитай пак след месец — следим пазара всеки ден.", 18)
                    + button(ctx.site(intent == Intent.SELL ? "/prodavam" : "/kupuvam", utm.content("nodata")),
                    "Провери друга кола");
        } else {
            String shownMid = band.lowCertainty() ? EmailFormat.eurApprox(band.mid()) : EmailFormat.eur(band.mid());
            String subjectMid = band.lowCertainty() ? shownMid.substring(1) : shownMid;
            String content = band.lowCertainty() ? "lowdata" : "solid";
            if (intent == Intent.SELL) {
                subject = "Твоят " + carName + ": около " + subjectMid;
                preheader = days.median != null
                        ? "Коли като твоята се продават за ~" + EmailFormat.days(days.median) + ". Вътре е пълната оценка."
                        : "Бърза продажба, пазарна цена и горна граница — по реални данни.";
                body = heading
                        + EmailBrand.priceBlock("Пазарна цена", shownMid, band.lowCertainty(),
                        days.line("Продава се обикновено за"),
                        "Бърза продажба", EmailFormat.eur(band.low()),
                        "С повече търпение", EmailFormat.eur(band.high()))
                        + p("Искаш да продадеш бързо — цели се към " + EmailFormat.eur(band.low())
                        + ". Можеш да почакаш — към " + EmailFormat.eur(band.high()) + ".", 18)
                        + methodBlock(data, car, asOf)
                        + button(ctx.site("/kupuvam", utm.content(content)), "Провери кола преди покупка")
                        + secondaryLink(ctx.site("/za-avtokashti", utm.content("dealer")),
                        "Имаш автокъща? Виж всичките си коли спрямо пазара →");
            } else {
                Integer gap = data.modelStats().askingGapPct();
                boolean showGap = gap != null && gap > 0;
                subject = carName + ": реалната цена е ~" + subjectMid;
                preheader = showGap
                        ? "Обявите са средно " + gap + "% над реалните продажби. Ето справедливата цена."
                        : days.median != null
                        ? "Такива коли стоят на пазара ~" + EmailFormat.days(days.median) + ". Това е твоят коз в преговорите."
                        : "Изгодна сделка, справедлива цена и надплащане — по реални данни.";
                String gapLine = showGap
                        ? p("Продавачите обявяват средно с " + gap + "% над цената, на която реално продават — "
                        + "пазарлъкът е нормален.", 18)
                        : "";
                String haggle = days.median != null
                        ? callout(EmailBrand.Tone.NEUTRAL, "<strong>Колко дълго стоят такива коли?</strong> Обикновено ~"
                        + EmailFormat.days(days.median) + ". Ако тази е обявена от много повече, продавачът вероятно "
                        + "ще свали цената — питай смело.")
                        : "";
                body = heading
                        + EmailBrand.priceBlock("Справедлива цена", shownMid, band.lowCertainty(), null,
                        "Изгодна сделка под", EmailFormat.eur(band.low()),
                        "Надплащаш над", EmailFormat.eur(band.high()))
                        + gapLine
                        + haggle
                        + methodBlock(data, car, asOf)
                        + button(ctx.site("/kupuvam", utm.content(content)), "Провери друга кола");
            }
        }

        String html = EmailBrand.page(ctx, "Оценка на " + carName, preheader, body, Footer.consumer(FOOTER_REASON));
        return new EmailMessage(car.email(), subject, html).withCategory(EmailCategory.CONSUMER);
    }

    /**
     * "Как изчислихме": where the band came from, how far the comparables widened (omitted when
     * they didn't), and what it rests on. An amber dot marks a low-certainty band.
     */
    private static String methodBlock(ConsumerReportData data, ConsumerValuationCommand car, Instant asOf) {
        MarketPriceBand band = data.band();
        String source = switch (band.source()) {
            case SOLD -> "По реално продадени коли като твоята за последните 3 месеца, не по обявите.";
            case SOLD_THIN -> "По реално продадени коли като твоята, но са малко на брой — приеми цената като ориентир.";
            case LISTING_ANCHORED -> "Скоро са продадени малко такива коли, затова тръгнахме от обявите в момента "
                    + "минус обичайния пазарлък.";
        };
        String scope = switch (data.scope()) {
            case SPEC -> "";
            case PS_RELAXED -> " Включихме всички мощности на " + esc(car.model()) + " от това поколение.";
            case YEAR_WIDENED -> " Включихме и коли от " + data.sliceFilter().getMinYear() + "–"
                    + EmailFormat.year(data.sliceFilter().getMaxYear()) + ".";
            case GENERATION -> " Сравнихме с всички " + esc(car.make()) + " " + esc(car.model()) + " ("
                    + esc(car.generation()) + ").";
        };
        ConfigStatsView slice = data.sliceStats();
        String dot = band.lowCertainty()
                ? "<span class=\"t-amber\" style=\"color:" + EmailBrand.AMBER_TEXT + ";font-size:16px;\">●</span>&nbsp;"
                : "";
        return callout(EmailBrand.Tone.NEUTRAL,
                "<strong class=\"t-ink\" style=\"color:" + EmailBrand.INK + ";\">" + dot + "Как изчислихме</strong><br>"
                        + "<span style=\"font-size:14px;line-height:21px;\">" + source + scope
                        + " На база " + slice.soldCount() + " продажби и " + slice.activeCount()
                        + " обяви. Към " + EmailFormat.date(asOf) + "</span>");
    }

    private static String carDetails(ConsumerValuationCommand car) {
        StringBuilder details = new StringBuilder(EmailFormat.year(car.year()));
        if (car.km() != null) {
            details.append(" · ").append(EmailFormat.km(car.km()));
        }
        if (car.fuel() != null && !car.fuel().isBlank()) {
            details.append(" · ").append(esc(FUEL_LABELS.getOrDefault(car.fuel().toLowerCase(Locale.ROOT), car.fuel())));
        }
        if (car.ps() != null) {
            details.append(" · ").append(EmailFormat.ps(car.ps()));
        }
        if (Boolean.TRUE.equals(car.allWheelDrive())) {
            details.append(" · 4x4");
        }
        return details.toString();
    }

    /** Days-to-sell from the slice, falling back to the whole generation when the slice is RED. */
    private record Days(Integer median, Integer p25, Integer p75) {

        static Days of(ConfigStatsView slice, ConfigStatsView model) {
            ConfigStatsView source = slice.dtsMedian() != null ? slice : model;
            return new Days(source.dtsMedian(), source.dtsP25(), source.dtsP75());
        }

        String line(String lead) {
            if (median == null) {
                return null;
            }
            String range = p25 != null && p75 != null ? " (между " + p25 + " и " + p75 + ")" : "";
            return lead + " ~" + EmailFormat.days(median) + range;
        }
    }
}
