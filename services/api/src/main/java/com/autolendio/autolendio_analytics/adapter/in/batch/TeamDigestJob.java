package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.domain.port.in.admin.SendTeamDigestUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Posts the team digest to Telegram every morning. Without {@code TELEGRAM_BOT_TOKEN} and
 * {@code TELEGRAM_CHAT_ID} it runs and sends nothing, so a local copy of production stays quiet.
 */
@Component
@RequiredArgsConstructor
public class TeamDigestJob {

    private final SendTeamDigestUseCase teamDigest;

    @Scheduled(cron = "${app.team-digest.cron:0 0 9 * * *}", zone = "Europe/Sofia")
    public void sendDailyDigest() {
        teamDigest.sendDailyDigest();
    }
}
