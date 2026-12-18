package com.autolendio.autolendio_analytics.domain.port.out.system;

import com.autolendio.autolendio_analytics.domain.model.system.TeamChatButton;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatUpdate;

import java.util.List;

/**
 * What comes back from the team chat: commands typed there and presses of our buttons. Messages from any other
 * chat, and anything that is neither, are dropped.
 */
public interface TeamChatInboxPort {

    /**
     * Everything received since the last call, oldest first. Each update is returned once: fetching marks it read.
     * Throws when the chat cannot be reached.
     */
    List<TeamChatUpdate> fetchNewUpdates();

    /** The small notice the presser sees. Throws when the chat refuses it (a press is only answerable briefly). */
    void answerButtonPress(String pressId, String notice);

    /** Replaces every button under a message, one per row; an empty list removes them. Throws when refused. */
    void replaceButtons(long messageId, List<TeamChatButton> buttons);
}
