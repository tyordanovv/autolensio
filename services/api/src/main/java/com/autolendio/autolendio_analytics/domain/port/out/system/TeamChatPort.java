package com.autolendio.autolendio_analytics.domain.port.out.system;

/**
 * The team's internal chat (a Telegram channel): messages for us, never for customers.
 *
 * <p>Text is Telegram's HTML subset ({@code <b>}, {@code <i>}, {@code <a href>}, {@code <code>}), with every
 * value that came from a user escaped. No tag may span a line break: a long message is split between lines.
 */
public interface TeamChatPort {

    /** False until both the bot token and the chat id are set; nothing is sent then. */
    boolean isConfigured();

    /** Throws when the chat refuses the message or cannot be reached. */
    void post(String html);
}
