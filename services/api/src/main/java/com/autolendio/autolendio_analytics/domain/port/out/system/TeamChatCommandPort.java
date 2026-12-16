package com.autolendio.autolendio_analytics.domain.port.out.system;

import com.autolendio.autolendio_analytics.domain.model.system.TeamChatCommand;

import java.util.List;

/** Commands typed in the team chat. Messages from any other chat, and anything that is not a command, are dropped. */
public interface TeamChatCommandPort {

    /**
     * The commands received since the last call, oldest first. Each is returned once: fetching marks them read.
     * Throws when the chat cannot be reached.
     */
    List<TeamChatCommand> fetchNewCommands();
}
