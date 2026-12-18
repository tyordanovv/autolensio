package com.autolendio.autolendio_analytics.domain.model.system;

/** Something that arrived from the team chat: a typed command or a press of one of our buttons. */
public sealed interface TeamChatUpdate permits TeamChatCommand, TeamChatButtonPress {
}
