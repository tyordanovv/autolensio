package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.domain.port.in.admin.HandleTeamChatCommandsUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Checks the team's Telegram chat for commands every few seconds (short polling: each call returns at once, so the
 * shared scheduler thread is never held). Does nothing while Telegram is not configured.
 */
@Component
@RequiredArgsConstructor
public class TeamChatPollJob {

    private final HandleTeamChatCommandsUseCase commands;

    @Scheduled(fixedDelayString = "${app.telegram.poll-interval-ms:5000}", initialDelay = 15_000)
    public void handleNewCommands() {
        commands.handleNewCommands();
    }
}
