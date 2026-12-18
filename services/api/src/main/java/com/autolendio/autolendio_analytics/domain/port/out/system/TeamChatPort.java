package com.autolendio.autolendio_analytics.domain.port.out.system;

import com.autolendio.autolendio_analytics.domain.model.system.TeamChatButton;

import java.util.List;

/**
 * The team's internal chat (a Telegram group): messages for us, never for customers.
 *
 * <p>Text is Telegram's HTML subset ({@code <b>}, {@code <i>}, {@code <a href>}, {@code <code>}), with every
 * value that came from a user escaped. No tag may span a line break: a long message is split between lines.
 */
public interface TeamChatPort {

    /** False until both the bot token and the chat id are set; nothing is sent then. */
    boolean isConfigured();

    /** Throws when the chat refuses the message or cannot be reached. */
    default void post(String html) {
        post(html, List.of());
    }

    /**
     * Posts with buttons under it, one per row. A message long enough to be split carries them under its last part.
     * Throws when the chat refuses the message or cannot be reached.
     */
    void post(String html, List<TeamChatButton> buttons);
}
