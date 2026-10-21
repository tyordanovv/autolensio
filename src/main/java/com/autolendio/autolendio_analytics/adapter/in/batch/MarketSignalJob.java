package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.application.dto.govdata.MarketSignalRun;
import com.autolendio.autolendio_analytics.domain.port.in.admin.BestSellerCampaignUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.MarketSignalAdminUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Daily check, an hour after the МВР ingest: stores a market-signal run when one is due (first run of the month,
 * or a newer МВР month), and then drafts that month's "Пазарни сигнали" email for an admin to review and send.
 * The draft step is skipped when this month's draft already exists, so a second run in a month only refreshes
 * the screen.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MarketSignalJob {

    private final MarketSignalAdminUseCase marketSignals;
    private final BestSellerCampaignUseCase campaigns;

    @Value("${app.market-signals.enabled:true}")
    private boolean enabled;

    @Scheduled(cron = "${app.market-signals.cron:0 30 7 * * *}", zone = "Europe/Sofia")
    public void run() {
        if (!enabled) {
            return;
        }
        Optional<MarketSignalRun> run;
        try {
            run = marketSignals.computeIfDue();
        } catch (RuntimeException e) {
            log.error("Market-signal run failed", e);
            return;
        }
        run.ifPresent(r -> {
            try {
                campaigns.generateMarketSignalsDraft(r.asOf());
            } catch (RuntimeException e) {
                log.error("Market-signals email draft failed for run as of {}", r.asOf(), e);
            }
        });
    }
}
