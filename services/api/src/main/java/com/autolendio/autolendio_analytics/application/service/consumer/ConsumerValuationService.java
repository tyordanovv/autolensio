package com.autolendio.autolendio_analytics.application.service.consumer;

import com.autolendio.autolendio_analytics.application.comparables.ComparableSlice;
import com.autolendio.autolendio_analytics.application.comparables.ComparableSliceResolver;
import com.autolendio.autolendio_analytics.application.comparables.ComparableSpec;
import com.autolendio.autolendio_analytics.application.comparables.MarketPriceBandResolver;
import com.autolendio.autolendio_analytics.application.dto.comparables.MarketPriceBand;
import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerReportData;
import com.autolendio.autolendio_analytics.application.dto.consumer.ConsumerValuationCommand;
import com.autolendio.autolendio_analytics.application.email.ConsumerReportEmailTemplates;
import com.autolendio.autolendio_analytics.domain.model.consumer.ConsumerLead;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.port.in.consumer.ConsumerValuationUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.consumer.ConsumerLeadCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.consumer.ConsumerLeadQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Public-facing valuation flow: no account, no quota — the lead itself is the value
 * exchanged for the report. Comparables come from the shared
 * {@link ComparableSliceResolver} and the band from {@link MarketPriceBandResolver}, the
 * same two components the dealer garage benchmark uses, so a consumer and a dealer asking
 * about the same car can never be shown different numbers. Sellers and buyers get the same
 * numbers with intent-specific framing.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ConsumerValuationService implements ConsumerValuationUseCase {

    /** One report per address per window — keeps the open endpoint from spamming inboxes. */
    private static final Duration RESEND_COOLDOWN = Duration.ofMinutes(15);

    private final ConsumerLeadQueryPort leadQueryPort;
    private final ConsumerLeadCommandPort leadCommandPort;
    private final ComparableSliceResolver sliceResolver;
    private final MarketPriceBandResolver bandResolver;
    private final ConsumerReportEmailTemplates emailTemplates;
    private final EmailNotificationPort emailPort;

    @Override
    public void requestSellValuation(ConsumerValuationCommand command) {
        handle(command, ConsumerLead.Intent.SELL);
    }

    @Override
    public void requestBuyValuation(ConsumerValuationCommand command) {
        handle(command, ConsumerLead.Intent.BUY);
    }

    private void handle(ConsumerValuationCommand command, ConsumerLead.Intent intent) {
        Instant now = Instant.now();
        Optional<ConsumerLead> existing = leadQueryPort.find(command.email(), intent);
        boolean withinCooldown = existing
                .map(ConsumerLead::getLastRequestedAt)
                .filter(last -> last.isAfter(now.minus(RESEND_COOLDOWN)))
                .isPresent();

        leadCommandPort.save(toLead(command, intent, existing.orElse(null), now));

        if (withinCooldown) {
            log.info("{} valuation re-requested within cooldown, skipping email: {}", intent, command.email());
            return;
        }

        ConsumerReportData data = buildReportData(command);

        EmailMessage report = intent == ConsumerLead.Intent.SELL
                ? emailTemplates.sellValuationReport(command, data)
                : emailTemplates.buyValuationReport(command, data);
        emailPort.send(report);
        log.info("{} valuation report queued for {} ({} {} {}, scope {})",
                intent, command.email(), command.make(), command.model(), command.generation(), data.scope());
    }

    private ConsumerReportData buildReportData(ConsumerValuationCommand command) {
        ComparableSliceResolver.Resolution resolution = sliceResolver.resolve(toSpec(command));
        ComparableSlice accepted = resolution.accepted();

        MarketPriceBand band = accepted.hasPriceSignal()
                ? bandResolver.resolve(
                        accepted.stats(),
                        accepted.soldPrices(),
                        accepted.askingPrices(),
                        resolution.generation().stats())
                : null;

        return new ConsumerReportData(
                accepted.stats(),
                resolution.generation().stats(),
                band,
                accepted.scope(),
                accepted.filter());
    }

    private static ComparableSpec toSpec(ConsumerValuationCommand c) {
        return new ComparableSpec(
                c.make(), c.model(), c.generation(),
                c.year(), c.km(), c.ps(),
                c.fuel(), c.allWheelDrive());
    }

    private static ConsumerLead toLead(ConsumerValuationCommand c,
                                       ConsumerLead.Intent intent,
                                       ConsumerLead existing,
                                       Instant now) {
        return ConsumerLead.builder()
                .email(c.email())
                .intent(intent)
                // a repeat submission without phone must not erase one we already have
                .phone(c.phone() != null && !c.phone().isBlank()
                        ? c.phone()
                        : existing != null ? existing.getPhone() : null)
                .make(c.make())
                .model(c.model())
                .generation(c.generation())
                .fuel(c.fuel())
                .allWheelDrive(c.allWheelDrive())
                .year(c.year())
                .km(c.km())
                .ps(c.ps())
                .requestCount(existing != null ? existing.getRequestCount() + 1 : 1)
                .createdAt(existing != null ? existing.getCreatedAt() : now)
                .lastRequestedAt(now)
                .build();
    }
}
