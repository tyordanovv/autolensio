package com.autolendio.autolendio_analytics.domain.model.system;

import java.util.List;

/**
 * Someone in the team chat pressed one of our buttons.
 *
 * @param id        the press, to answer it (the small notice the presser sees)
 * @param data      the pressed button's {@link TeamChatButton#data()}
 * @param pressedBy the presser's name as Telegram shows it
 * @param messageId the message the button is under
 * @param buttons   every button under that message as it was when pressed, in order
 */
public record TeamChatButtonPress(String id, String data, String pressedBy, long messageId,
                                  List<TeamChatButton> buttons) implements TeamChatUpdate {

    public TeamChatButtonPress {
        buttons = List.copyOf(buttons);
    }
}
