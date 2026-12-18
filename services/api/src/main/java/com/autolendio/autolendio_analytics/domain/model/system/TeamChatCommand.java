package com.autolendio.autolendio_analytics.domain.model.system;

import java.time.Instant;

/**
 * A command someone typed in the team chat, such as {@code /version}.
 *
 * @param name   lower case, without the slash or a {@code @botname} suffix: {@code "version"}
 * @param sentAt when it was sent, so commands left over from before a restart can be ignored
 */
public record TeamChatCommand(String name, Instant sentAt) implements TeamChatUpdate {
}
