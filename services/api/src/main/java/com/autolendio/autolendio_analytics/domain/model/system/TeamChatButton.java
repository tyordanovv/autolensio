package com.autolendio.autolendio_analytics.domain.model.system;

/**
 * A button under a team-chat message.
 *
 * @param label what the button says, plain text
 * @param data  what a press sends back, at most 64 bytes ({@code "contacted:<userId>"})
 */
public record TeamChatButton(String label, String data) {

    /** Telegram's limit on what a button sends back. */
    public static final int MAX_DATA_BYTES = 64;
}
