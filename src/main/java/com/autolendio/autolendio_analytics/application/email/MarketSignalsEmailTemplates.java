package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.application.dto.govdata.MarketSignalsView;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelSignalView;
import com.autolendio.autolendio_analytics.application.dto.govdata.SeasonalFactor;
import com.autolendio.autolendio_analytics.application.email.BestSellerEmailTemplates.CampaignContent;
import com.autolendio.autolendio_analytics.application.email.EmailBrand.CarRow;
import com.autolendio.autolendio_analytics.application.email.EmailBrand.Footer;
import com.autolendio.autolendio_analytics.application.email.EmailContext.Utm;
import com.autolendio.autolendio_analytics.domain.model.govdata.DepthTier;
import com.autolendio.autolendio_analytics.domain.model.govdata.SignalConfidence;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

import static com.autolendio.autolendio_analytics.application.email.EmailBrand.button;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.callout;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.carRows;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.esc;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.eyebrow;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.h1;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.h2;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.p;
import static com.autolendio.autolendio_analytics.application.email.EmailBrand.small;

/**
 * The monthly "Пазарни сигнали" campaign: up to five STOCK and five AVOID models from the latest run, each with
 * the numbers behind it, the season tip, and the same no-liability notice as the screen. Persisted as a DRAFT for
 * an admin to read before it goes out: these are automated statistical claims about named car models.
 *
 * <p>МВР counts are first registrations (imports and new cars), never sales, so no line here says "продадени"
 * about them; the speed numbers come from the listings we track.
 */
@Component
public class MarketSignalsEmailTemplates {

    static final int MAX_PER_LIST = 5;

    private static final String[] BG_MONTHS = {
            "януари", "февруари", "март", "април", "май", "юни",
            "юли", "август", "септември", "октомври", "ноември", "декември"
    };

    static final String DISCLAIMER = "Сигналите се изчисляват автоматично от данните на МВР (data.egov.bg) за първи "
            + "регистрации и от обявите за продажба, които следим. Възможни са грешки и непълни данни. Информацията е "
            + "ориентировъчна, не е финансов или инвестиционен съвет и Autolensio не носи отговорност за решения, "
            + "взети въз основа на нея.";

    private final EmailContext ctx;
    private final String signatureName;

    public MarketSignalsEmailTemplates(EmailContext ctx,
                                       @Value("${app.mail.signature-name:Екипът на Autolensio}") String signatureName) {
        this.ctx = ctx;
        this.signatureName = signatureName;
    }

    public CampaignContent render(String period, MarketSignalsView view) {
        YearMonth month = YearMonth.parse(period);
        String monthName = BG_MONTHS[month.getMonthValue() - 1];
        Utm utm = Utm.of("mkt", "market_signals_" + period);
        String signalsUrl = ctx.app("/market-signals", utm.content("signals"));

        List<ModelSignalView> stock = view.stock().stream().limit(MAX_PER_LIST).toList();
        List<ModelSignalView> avoid = view.avoid().stream().limit(MAX_PER_LIST).toList();

        StringBuilder body = new StringBuilder()
                .append(eyebrow("Пазарни сигнали · " + monthName + " " + month.getYear()))
                .append(h1("Какво си струва да заредите и при какво да внимавате"))
                .append(p("Здравейте, {{firstName|колега}}!", 16))
                .append(p("Сравнихме вноса на употребявани коли в България (данни на МВР) с броя на обявите и с това "
                        + "колко бързо се продават. Ето моделите, при които разликата е най-ясна.", 20));

        // Counted from the day the draft is rendered, like the screen: the reader cares about the months ahead of them.
        LocalDate today = LocalDate.now(EmailFormat.SOFIA);
        LocalDate tipFrom = view.asOf() != null && view.asOf().isAfter(today) ? view.asOf() : today;
        String tip = seasonTip(tipFrom, view.trends() == null ? List.of() : view.trends().seasonal());
        if (tip != null) {
            body.append(callout(EmailBrand.Tone.NEUTRAL, "<strong>Сезон.</strong> " + tip));
        }

        if (stock.isEmpty() && avoid.isEmpty()) {
            body.append(p("Този месец няма модел с достатъчно ясен сигнал, за да го посочим с име. Ще пишем пак "
                    + "следващия месец."));
        }
        if (!stock.isEmpty()) {
            body.append(h2("Струва си да заредите"))
                    .append(carRows(stock.stream().map(m -> stockRow(m, view.marketP30Pct(), signalsUrl)).toList()));
        }
        if (!avoid.isEmpty()) {
            body.append(h2("Внимавайте със зареждането"))
                    .append(carRows(avoid.stream().map(m -> avoidRow(m, signalsUrl)).toList()));
        }

        body.append(button(signalsUrl, "Вижте всички сигнали"))
                .append(small(esc(DISCLAIMER), 16))
                .append(p("Поздрави,<br>" + esc(signatureName), 24));

        String html = EmailBrand.page(ctx, "Пазарни сигнали за " + monthName, preheader(stock, avoid), body.toString(),
                Footer.marketing("Получавате този преглед, защото сте се абонирали за пазарни новини от Autolensio. "
                        + "Отговорете — четем всичко."));
        return new CampaignContent("Пазарни сигнали за " + monthName + ": какво да заредите", html);
    }

    private CarRow stockRow(ModelSignalView m, Double marketP30, String href) {
        String why = pct(m.p30Pct()) + " от обявите се продават до 30" + EmailFormat.NBSP + "дни"
                + (marketP30 == null ? "" : " (средно за пазара: " + pct(marketP30) + ")")
                + ", а обявите са малко спрямо вноса.";
        return new CarRow(title(m), "Бързо се продава" + confidenceSuffix(m), why, facts(m),
                EmailBrand.Tone.TEAL, href);
    }

    private CarRow avoidRow(ModelSignalView m, String href) {
        String why;
        if (m.depthTier() == DepthTier.SATURATED && (m.mdsDays() == null || m.mdsDays() < 150)) {
            why = "Обявите са много спрямо вноса: " + pct(m.stale90Pct()) + " стоят над 90" + EmailFormat.NBSP + "дни.";
        } else {
            why = m.mdsDays() == null
                    ? "За последните 90 дни няма продажби при " + EmailFormat.number(m.activeCount()) + " обяви."
                    : "При сегашните продажби обявите стигат за ~" + EmailFormat.days(m.mdsDays()) + "; "
                    + pct(m.stale90Pct()) + " стоят над 90" + EmailFormat.NBSP + "дни.";
        }
        return new CarRow(title(m), "Бавно се продава" + confidenceSuffix(m), why, facts(m),
                EmailBrand.Tone.AMBER, href);
    }

    /** "Внос ~186/мес. · 881 обяви, колкото вноса за 4,7 мес.". */
    private static String facts(ModelSignalView m) {
        StringBuilder out = new StringBuilder("Внос ~")
                .append(EmailFormat.number(Math.round(m.usedImports12m() / 12.0))).append("/мес.");
        out.append(" · ").append(EmailFormat.number(m.activeCount())).append(EmailFormat.NBSP).append("обяви");
        if (m.supplyCoverMonths() != null) {
            out.append(", колкото вноса за ").append(months(m.supplyCoverMonths()));
        }
        return out.toString();
    }

    private static String confidenceSuffix(ModelSignalView m) {
        return m.confidence() == SignalConfidence.HIGH ? "" : " (предварителен сигнал)";
    }

    private static String title(ModelSignalView m) {
        return esc(EmailFormat.make(m.make()) + " " + m.model());
    }

    /**
     * One line about the next month that moves used imports at least 5% off the trend, or null when neither of
     * the next two does. Imports and tracked sales move together month to month (r = 0.90 per working day), so
     * the calendar is a fair proxy for buyer activity.
     */
    static String seasonTip(LocalDate from, List<SeasonalFactor> factors) {
        if (from == null || factors == null || factors.size() != 12) {
            return null;
        }
        for (int ahead = 1; ahead <= 2; ahead++) {
            int month = from.plusMonths(ahead).getMonthValue();
            double f = factors.get(month - 1).factor();
            int pct = (int) Math.round(Math.abs(f - 1) * 100);
            String name = BG_MONTHS[month - 1];
            if (f >= 1.05) {
                return "През " + name + " вносът обикновено е с ~" + pct + "% над средното и пазарът се раздвижва. "
                        + "Добре е да заредите преди това.";
            }
            if (f <= 0.95) {
                return capitalize(name) + " обикновено е по-тих месец: вносът е с ~" + pct + "% под средното. "
                        + "Не зареждайте коли, които ще чакат купувач.";
            }
        }
        return null;
    }

    private static String pct(Double value) {
        return value == null ? "—" : Math.round(value) + "%";
    }

    private static String months(double value) {
        return String.format(Locale.ROOT, "%.1f", value).replace('.', ',') + EmailFormat.NBSP + "мес.";
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private String preheader(List<ModelSignalView> stock, List<ModelSignalView> avoid) {
        if (!stock.isEmpty()) {
            return EmailFormat.make(stock.get(0).make()) + " " + stock.get(0).model()
                    + " се продава по-бързо от средното. Вижте и при кои модели да внимавате.";
        }
        return avoid.isEmpty() ? "Вносът срещу обявите: какво се движи и какво стои."
                : "При кои модели обявите са повече, отколкото пазарът поема.";
    }
}
