package com.autolendio.autolendio_analytics.domain.port.in.admin;

/** Answers the commands typed in the team's Telegram chat, such as {@code /version}. */
public interface HandleTeamChatCommandsUseCase {
    void handleNewCommands();
}
