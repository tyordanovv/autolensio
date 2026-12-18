package com.autolendio.autolendio_analytics.adapter.out.telegram;

import com.autolendio.autolendio_analytics.domain.model.system.TeamChatButton;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatButtonPress;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatCommand;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatUpdate;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatInboxPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatPort;
import com.autolendio.autolendio_analytics.infrastructure.observability.OutboundHttpClients;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Posts to the team's Telegram group through the Bot API's {@code sendMessage}.
 *
 * <p>Commands and button presses are read by polling {@code getUpdates}, so the bot needs no public webhook. Only
 * one process may poll a bot: a second API instance with the same token would steal the first one's updates.
 *
 * <p>The token is part of the URL path ({@code /bot<token>/sendMessage}), so it is masked in the outbound call
 * log and cut out of every error message: an error that quoted the URL would put it in the job-failure log.
 */
@Component
public class TelegramBotAdapter implements TeamChatPort, TeamChatInboxPort {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** Telegram's limit is 4096 characters of text after parsing; the raw HTML is never shorter. */
    static final int MAX_MESSAGE_LENGTH = 4096;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(20);

    private final RestClient restClient;
    private final String botToken;
    private final String chatId;
    /** getUpdates' offset: one past the newest update seen, which also confirms everything before it to Telegram. */
    private final AtomicLong nextUpdateId = new AtomicLong(0);

    @Autowired
    public TelegramBotAdapter(@Value("${app.telegram.bot-token:}") String botToken,
                              @Value("${app.telegram.chat-id:}") String chatId,
                              @Value("${app.telegram.base-url:https://api.telegram.org}") String baseUrl,
                              OutboundHttpClients httpClients) {
        this(withTimeouts(httpClients.builder("telegram", TelegramBotAdapter::maskToken)), baseUrl, botToken, chatId);
    }

    TelegramBotAdapter(RestClient.Builder builder, String baseUrl, String botToken, String chatId) {
        this.botToken = botToken == null ? "" : botToken.strip();
        this.chatId = chatId == null ? "" : chatId.strip();
        // The token goes into the base URL as is: as a URI variable it would be strictly encoded (':' → %3A).
        this.restClient = builder.baseUrl(baseUrl + "/bot" + this.botToken).build();
    }

    private static RestClient.Builder withTimeouts(RestClient.Builder builder) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return builder.requestFactory(requestFactory);
    }

    /** {@code /bot123:ABC/sendMessage} → {@code /bot***}{@code /sendMessage}, for the outbound call log. */
    static String maskToken(String path) {
        return path.replaceFirst("^/bot[^/]*", "/bot***");
    }

    @Override
    public boolean isConfigured() {
        return !botToken.isEmpty() && !chatId.isEmpty();
    }

    @Override
    public void post(String html, List<TeamChatButton> buttons) {
        requireConfigured();
        List<String> parts = split(html);
        for (int i = 0; i < parts.size(); i++) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("chat_id", chatId);
            body.put("text", parts.get(i));
            body.put("parse_mode", "HTML");
            body.put("link_preview_options", Map.of("is_disabled", true));
            if (i == parts.size() - 1 && !buttons.isEmpty()) {
                body.put("reply_markup", keyboard(buttons));
            }
            call("sendMessage", body);
        }
    }

    @Override
    public void answerButtonPress(String pressId, String notice) {
        requireConfigured();
        call("answerCallbackQuery", Map.of("callback_query_id", pressId, "text", notice));
    }

    @Override
    public void replaceButtons(long messageId, List<TeamChatButton> buttons) {
        requireConfigured();
        call("editMessageReplyMarkup", Map.of(
                "chat_id", chatId,
                "message_id", messageId,
                "reply_markup", keyboard(buttons)));
    }

    /** One button per row: a name is the whole label, so two side by side would both be cut short. */
    private static Map<String, Object> keyboard(List<TeamChatButton> buttons) {
        List<List<Map<String, String>>> rows = buttons.stream()
                .map(button -> List.of(Map.of("text", button.label(), "callback_data", button.data())))
                .toList();
        return Map.of("inline_keyboard", rows);
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw new IllegalStateException("Telegram is not configured (app.telegram.bot-token, app.telegram.chat-id)");
        }
    }

    private void call(String method, Map<String, Object> body) {
        try {
            restClient.post()
                    .uri("/" + method)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            // No cause: its message ("I/O error on POST request for https://api.telegram.org/bot<token>/...")
            // would be logged with the stack trace.
            throw new IllegalStateException("Telegram " + method + " failed: " + redact(e.getMessage()));
        }
    }

    @Override
    public List<TeamChatUpdate> fetchNewUpdates() {
        if (!isConfigured()) {
            return List.of();
        }
        String body;
        try {
            // A GET, so the 5-second poll logs at DEBUG. timeout=0: answer at once, never hold the scheduler.
            body = restClient.get()
                    .uri(builder -> builder.path("/getUpdates")
                            .queryParam("offset", nextUpdateId.get())
                            .queryParam("timeout", 0)
                            .build())
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException e) {
            throw new IllegalStateException("Telegram getUpdates failed: " + redact(e.getMessage()));
        }
        return readUpdates(body);
    }

    List<TeamChatUpdate> readUpdates(String body) {
        JsonNode root;
        try {
            root = MAPPER.readTree(body == null ? "{}" : body);
        } catch (IOException e) {
            throw new IllegalStateException("Telegram getUpdates returned unreadable JSON");
        }
        if (!root.path("ok").asBoolean(false)) {
            throw new IllegalStateException("Telegram getUpdates refused: " + root.path("description").asText("?"));
        }
        List<TeamChatUpdate> updates = new ArrayList<>();
        for (JsonNode update : root.path("result")) {
            nextUpdateId.accumulateAndGet(update.path("update_id").asLong() + 1, Math::max);
            if (update.has("callback_query")) {
                TeamChatButtonPress press = buttonPress(update.get("callback_query"));
                if (press != null) {
                    updates.add(press);
                }
                continue;
            }
            JsonNode message = update.has("message") ? update.get("message") : update.path("channel_post");
            if (message.isMissingNode() || !isTeamChat(message.path("chat"))) {
                continue;
            }
            String name = commandName(message.path("text").asText(""));
            if (name != null) {
                updates.add(new TeamChatCommand(name, Instant.ofEpochSecond(message.path("date").asLong())));
            }
        }
        return updates;
    }

    /** Null for a press under a message in another chat, or one too old for Telegram to say where it was. */
    private TeamChatButtonPress buttonPress(JsonNode callback) {
        JsonNode message = callback.path("message");
        if (message.isMissingNode() || !isTeamChat(message.path("chat"))) {
            return null;
        }
        List<TeamChatButton> buttons = new ArrayList<>();
        for (JsonNode row : message.path("reply_markup").path("inline_keyboard")) {
            for (JsonNode button : row) {
                if (button.has("callback_data")) {
                    buttons.add(new TeamChatButton(button.path("text").asText(""), button.path("callback_data").asText()));
                }
            }
        }
        return new TeamChatButtonPress(callback.path("id").asText(), callback.path("data").asText(""),
                displayName(callback.path("from")), message.path("message_id").asLong(), buttons);
    }

    /** "Тихомир Йорданов", else "@username", else a stand-in: Telegram users need not have either. */
    private static String displayName(JsonNode from) {
        String name = (from.path("first_name").asText("") + " " + from.path("last_name").asText("")).strip();
        if (!name.isEmpty()) {
            return name;
        }
        String username = from.path("username").asText("");
        return username.isEmpty() ? "член на екипа" : "@" + username;
    }

    /** The configured chat id is a number (-5312911839) or a channel's @username. */
    private boolean isTeamChat(JsonNode chat) {
        if (chatId.startsWith("@")) {
            return chatId.equalsIgnoreCase("@" + chat.path("username").asText(""));
        }
        return chatId.equals(chat.path("id").asText());
    }

    /**
     * "/Version@autolensio_bot now" → "version"; null for anything that is not a command. Any @suffix is accepted:
     * in privacy mode Telegram only delivers a command addressed to another bot to that bot.
     */
    static String commandName(String text) {
        if (!text.startsWith("/")) {
            return null;
        }
        String first = text.substring(1).split("\\s+", 2)[0];
        int at = first.indexOf('@');
        String name = (at >= 0 ? first.substring(0, at) : first).toLowerCase(Locale.ROOT);
        return name.isEmpty() ? null : name;
    }

    private String redact(String message) {
        if (message == null) {
            return "(no message)";
        }
        return botToken.isEmpty() ? message : message.replace(botToken, "***");
    }

    /**
     * Cuts a message into parts Telegram accepts, between paragraphs where it can and between lines where a
     * paragraph alone is too long. A line is never cut, so a tag that stays on one line is never broken; a
     * single line over the limit (which the digest never writes) is sent as is and refused by Telegram.
     */
    static List<String> split(String text) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String paragraph : text.strip().split("\n\n")) {
            if (paragraph.length() > MAX_MESSAGE_LENGTH) {
                String separator = "\n\n";
                for (String line : paragraph.split("\n")) {
                    append(parts, current, line, separator);
                    separator = "\n";
                }
            } else {
                append(parts, current, paragraph, "\n\n");
            }
        }
        if (!current.isEmpty()) {
            parts.add(current.toString());
        }
        return parts;
    }

    private static void append(List<String> parts, StringBuilder current, String piece, String separator) {
        if (!current.isEmpty() && current.length() + separator.length() + piece.length() > MAX_MESSAGE_LENGTH) {
            parts.add(current.toString());
            current.setLength(0);
        }
        if (!current.isEmpty()) {
            current.append(separator);
        }
        current.append(piece);
    }
}
