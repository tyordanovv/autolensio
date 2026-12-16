package com.autolendio.autolendio_analytics.adapter.out.telegram;

import com.autolendio.autolendio_analytics.domain.model.system.TeamChatCommand;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatCommandPort;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Posts to the team's Telegram channel through the Bot API's {@code sendMessage}. The bot must be an
 * administrator of the channel with the right to post.
 *
 * <p>Commands are read by polling {@code getUpdates}, so the bot needs no public webhook. Only one process may poll
 * a bot: a second API instance with the same token would steal the first one's commands.
 *
 * <p>The token is part of the URL path ({@code /bot<token>/sendMessage}), so it is masked in the outbound call
 * log and cut out of every error message: an error that quoted the URL would put it in the job-failure log.
 */
@Component
public class TelegramBotAdapter implements TeamChatPort, TeamChatCommandPort {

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
    public void post(String html) {
        if (!isConfigured()) {
            throw new IllegalStateException("Telegram is not configured (app.telegram.bot-token, app.telegram.chat-id)");
        }
        for (String part : split(html)) {
            send(part);
        }
    }

    private void send(String text) {
        try {
            restClient.post()
                    .uri("/sendMessage")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "chat_id", chatId,
                            "text", text,
                            "parse_mode", "HTML",
                            "link_preview_options", Map.of("is_disabled", true)))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            // No cause: its message ("I/O error on POST request for https://api.telegram.org/bot<token>/...")
            // would be logged with the stack trace.
            throw new IllegalStateException("Telegram sendMessage failed: " + redact(e.getMessage()));
        }
    }

    @Override
    public List<TeamChatCommand> fetchNewCommands() {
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
        return readCommands(body);
    }

    List<TeamChatCommand> readCommands(String body) {
        JsonNode root;
        try {
            root = MAPPER.readTree(body == null ? "{}" : body);
        } catch (IOException e) {
            throw new IllegalStateException("Telegram getUpdates returned unreadable JSON");
        }
        if (!root.path("ok").asBoolean(false)) {
            throw new IllegalStateException("Telegram getUpdates refused: " + root.path("description").asText("?"));
        }
        List<TeamChatCommand> commands = new ArrayList<>();
        for (JsonNode update : root.path("result")) {
            nextUpdateId.accumulateAndGet(update.path("update_id").asLong() + 1, Math::max);
            JsonNode message = update.has("message") ? update.get("message") : update.path("channel_post");
            if (message.isMissingNode() || !isTeamChat(message.path("chat"))) {
                continue;
            }
            String name = commandName(message.path("text").asText(""));
            if (name != null) {
                commands.add(new TeamChatCommand(name, Instant.ofEpochSecond(message.path("date").asLong())));
            }
        }
        return commands;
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
