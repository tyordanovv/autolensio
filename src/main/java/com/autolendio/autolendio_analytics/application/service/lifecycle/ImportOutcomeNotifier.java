package com.autolendio.autolendio_analytics.application.service.lifecycle;

import com.autolendio.autolendio_analytics.application.dto.comparables.MarketAging;
import com.autolendio.autolendio_analytics.application.dto.comparables.MarketPriceBand;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportedOfferView;
import com.autolendio.autolendio_analytics.application.dto.dealer.GarageBenchmarkView;
import com.autolendio.autolendio_analytics.application.dto.dealer.GarageBenchmarkView.Verdict;
import com.autolendio.autolendio_analytics.application.email.EmailFormat;
import com.autolendio.autolendio_analytics.application.email.EmailTemplates;
import com.autolendio.autolendio_analytics.application.email.GarageEmailTemplates;
import com.autolendio.autolendio_analytics.application.email.GarageEmailTemplates.CarHighlight;
import com.autolendio.autolendio_analytics.application.email.GarageEmailTemplates.ImportDone;
import com.autolendio.autolendio_analytics.application.email.TrackedEmailSender;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.car.DealerImportFinished;
import com.autolendio.autolendio_analytics.domain.model.system.LifecycleEmail;
import com.autolendio.autolendio_analytics.domain.port.in.car.DealerOfferImportUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.car.GarageBenchmarkUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.LifecycleEmailLogPort;
import com.autolendio.autolendio_analytics.infrastructure.mail.NotificationProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reacts to a finished storefront import — the moment a dealer either sees their cars or hits a
 * wall. On the first success the dealer gets "your cars are in the garage" with the one car
 * most worth a look; a failure gets a retry link (at most once a day); and the team is alerted
 * about both, since either is worth a phone call during the pilot.
 *
 * <p>Re-imports after the first success send nothing to the dealer: the garage updates nightly
 * on its own, and the email is an onboarding milestone, not a receipt.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ImportOutcomeNotifier {

    private static final ZoneId SOFIA = ZoneId.of("Europe/Sofia");

    private final UserQueryPort userQueryPort;
    private final GarageBenchmarkUseCase garageBenchmarkUseCase;
    private final DealerOfferImportUseCase dealerOfferImportUseCase;
    private final LifecycleEmailLogPort logPort;
    private final TrackedEmailSender trackedEmailSender;
    private final GarageEmailTemplates garageEmailTemplates;
    private final EmailTemplates emailTemplates;
    private final EmailNotificationPort emailNotificationPort;
    private final NotificationProperties notificationProperties;

    @EventListener
    public void onImportFinished(DealerImportFinished event) {
        Optional<User> found = userQueryPort.findById(event.userId());
        if (found.isEmpty()) {
            return;
        }
        User user = found.get();
        boolean succeeded = event.succeeded() && event.totalListings() > 0;
        boolean firstSuccess = succeeded && !logPort.existsForUser(event.userId(), LifecycleEmail.Type.IMPORT_DONE);

        if (!succeeded || firstSuccess) {
            alertTeam(user, event, succeeded);
        }
        if (firstSuccess) {
            sendImportDone(user, event);
        } else if (!succeeded) {
            trackedEmailSender.send(user, LifecycleEmail.Type.IMPORT_FAILED, LocalDate.now(SOFIA).toString(),
                    garageEmailTemplates.importFailed(user.getEmail().value(), event.storefrontUrl()));
        }
    }

    private void sendImportDone(User user, DealerImportFinished event) {
        String userId = user.getId().value();
        List<GarageBenchmarkView> cars;
        Map<Long, DealerImportedOfferView> offers;
        try {
            cars = garageBenchmarkUseCase.benchmarkGarage(userId).stream()
                    .filter(b -> b.source() == GarageBenchmarkView.Source.IMPORTED)
                    .toList();
            offers = dealerOfferImportUseCase.getImportedOffers(userId).stream()
                    .collect(Collectors.toMap(DealerImportedOfferView::id, Function.identity(), (a, b) -> a));
        } catch (RuntimeException e) {
            log.warn("Could not benchmark garage for import email, user {}: {}", userId, e.getMessage());
            return;
        }
        if (cars.isEmpty()) {
            // Listings found but none matched a tracked model: an email saying "0 cars" helps
            // nobody. The team alert already went out, which is where this case gets handled.
            return;
        }

        ImportDone data = new ImportDone(
                event.storefrontUrl(),
                cars.size(),
                (int) cars.stream().filter(c -> c.verdict() == Verdict.BELOW_MARKET
                        || c.verdict() == Verdict.AT_MARKET || c.verdict() == Verdict.ABOVE_MARKET).count(),
                (int) cars.stream().filter(c -> c.verdict() == Verdict.OVERPRICED).count(),
                (int) cars.stream().filter(c -> agingOf(c) == MarketAging.Verdict.SLOW
                        || agingOf(c) == MarketAging.Verdict.STUCK).count(),
                (int) cars.stream().filter(ImportOutcomeNotifier::needsAttention).count(),
                highlight(cars, offers),
                event.reserved(),
                event.incompleteScan());
        trackedEmailSender.send(user, LifecycleEmail.Type.IMPORT_DONE, "first",
                garageEmailTemplates.importDone(user.getEmail().value(), data));
    }

    private void alertTeam(User user, DealerImportFinished event, boolean succeeded) {
        for (String recipient : notificationProperties.newRegistrationRecipients()) {
            try {
                emailNotificationPort.send(emailTemplates.importAlert(recipient, user, event.storefrontUrl(),
                        succeeded, event.totalListings(), event.error()));
            } catch (RuntimeException e) {
                log.warn("Import alert failed to send: recipient={}, userId={}: {}",
                        recipient, user.getId().value(), e.getMessage());
            }
        }
    }

    /**
     * "Needs attention" is deliberately narrow: STUCK against live competition, or a price well
     * off the band. BELOW/ABOVE_MARKET is the normal haggling range and is not flagged.
     */
    static boolean needsAttention(GarageBenchmarkView car) {
        return agingOf(car) == MarketAging.Verdict.STUCK
                || car.verdict() == Verdict.OVERPRICED
                || car.verdict() == Verdict.UNDERPRICED;
    }

    /** The single car to show: STUCK first, then OVERPRICED, then UNDERPRICED; the largest gap wins a tie. */
    static CarHighlight highlight(List<GarageBenchmarkView> cars, Map<Long, DealerImportedOfferView> offers) {
        return cars.stream()
                .filter(ImportOutcomeNotifier::needsAttention)
                .filter(c -> offers.containsKey(c.itemId()))
                .min(Comparator.comparingInt(ImportOutcomeNotifier::priority)
                        .thenComparingInt(c -> -Math.abs(c.priceDeltaPct() == null ? 0 : c.priceDeltaPct())))
                .map(c -> describe(c, offers.get(c.itemId())))
                .orElse(null);
    }

    private static int priority(GarageBenchmarkView car) {
        if (agingOf(car) == MarketAging.Verdict.STUCK) {
            return 0;
        }
        return car.verdict() == Verdict.OVERPRICED ? 1 : 2;
    }

    static CarHighlight describe(GarageBenchmarkView car, DealerImportedOfferView offer) {
        StringBuilder title = new StringBuilder(offer.make() + " " + offer.model());
        if (offer.year() != null) {
            title.append(" · ").append(offer.year());
        }
        if (offer.km() != null) {
            title.append(" · ").append(EmailFormat.km(offer.km()));
        }
        MarketPriceBand band = car.marketBand();
        String priceFacts = car.askingPrice() == null
                ? ""
                : "Цена " + EmailFormat.eur(car.askingPrice())
                        + (band != null ? " · пазар " + EmailFormat.eur(band.mid()) : "");
        String key = "imported:" + car.itemId();

        if (agingOf(car) == MarketAging.Verdict.STUCK) {
            MarketAging aging = car.aging();
            String days = aging.daysListed() != null ? " · " + EmailFormat.days(aging.daysListed()) : "";
            String why = aging.agePercentile() != null
                    ? "— по-дълго от " + Math.max(1, aging.agePercentile() / 10) + " от 10 подобни обяви"
                    : "— по-дълго от почти всички подобни обяви";
            String delta = band != null && car.priceDeltaPct() != null && car.priceDeltaPct() != 0
                    ? " (" + EmailFormat.signedPercent(car.priceDeltaPct()) + ")"
                    : "";
            return new CarHighlight(title.toString(), "Застояла" + days, why, priceFacts + delta, true, key);
        }
        String pct = car.priceDeltaPct() != null ? " · " + EmailFormat.signedPercent(car.priceDeltaPct()) : "";
        if (car.verdict() == Verdict.OVERPRICED) {
            return new CarHighlight(title.toString(), "Доста над пазара" + pct, "", priceFacts, true, key);
        }
        // A euro figure only on a solid, sold-based band: on a listing-anchored or thin one it
        // would be precision the data does not have.
        String gap = band != null && band.source() == MarketPriceBand.Source.SOLD && car.askingPrice() != null
                ? " · ~" + EmailFormat.eur(band.mid().subtract(car.askingPrice()).abs()) + " под пазара"
                : "";
        return new CarHighlight(title.toString(), "Доста под пазара" + pct, "— проверете цената", priceFacts + gap,
                false, key);
    }

    private static MarketAging.Verdict agingOf(GarageBenchmarkView car) {
        return car.aging() == null ? MarketAging.Verdict.UNKNOWN : car.aging().verdict();
    }
}
