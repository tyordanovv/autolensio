package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.domain.port.in.admin.TeamStatsUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Posts last week's numbers to the team chat on Monday mornings, after the daily digest. */
@Component
@RequiredArgsConstructor
public class TeamStatsJob {

    private final TeamStatsUseCase teamStats;

    @Scheduled(cron = "${app.team-stats.cron:0 5 9 * * MON}", zone = "Europe/Sofia")
    public void sendWeeklyStats() {
        teamStats.sendWeeklyStats();
    }
}
