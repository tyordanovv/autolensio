package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.domain.port.in.admin.TeamAlertUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The scheduled half of the team chat's failure alerts: the batch of 5xx counted since the last post, and the
 * morning check of the scraper. Failed cron jobs are reported as they fail, by {@code ScheduledJobLoggingAspect}.
 */
@Component
@RequiredArgsConstructor
public class TeamAlertJob {

    private final TeamAlertUseCase alerts;

    /** Fixed delay, so the job aspect neither logs it nor reports it: a failing alert must not alert. */
    @Scheduled(fixedDelayString = "${app.team-alerts.server-error-interval-ms:300000}", initialDelay = 60_000)
    public void postServerErrors() {
        alerts.postServerErrors();
    }

    @Scheduled(cron = "${app.team-alerts.scraper-check-cron:0 30 7 * * *}", zone = "Europe/Sofia")
    public void checkScraper() {
        alerts.checkScraper();
    }
}
