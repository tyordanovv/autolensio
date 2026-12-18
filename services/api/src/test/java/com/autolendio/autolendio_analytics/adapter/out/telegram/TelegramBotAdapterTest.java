package com.autolendio.autolendio_analytics.adapter.out.telegram;

import com.autolendio.autolendio_analytics.domain.model.system.TeamChatButton;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatButtonPress;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatCommand;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class TelegramBotAdapterTest {

    private static final String TOKEN = "123456:SECRET-token";
    private static final String SEND = "https://telegram.test/bot" + TOKEN + "/sendMessage";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

    private TelegramBotAdapter adapter(String token, String chatId) {
        return new TelegramBotAdapter(builder, "https://telegram.test", token, chatId);
    }

    @Test
    void postsHtmlToTheChannel() {
        server.expect(requestTo(SEND))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.chat_id").value("-1001234"))
                .andExpect(jsonPath("$.text").value("<b>Здравей</b>"))
                .andExpect(jsonPath("$.parse_mode").value("HTML"))
                .andExpect(jsonPath("$.link_preview_options.is_disabled").value(true))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        adapter(TOKEN, " -1001234 ").post("<b>Здравей</b>");

        server.verify();
    }

    @Test
    void isNotConfiguredWithoutBothTokenAndChat() {
        assertFalse(adapter("", "-1001234").isConfigured());
        assertFalse(adapter(TOKEN, " ").isConfigured());
        assertFalse(adapter(null, null).isConfigured());
        assertTrue(adapter(TOKEN, "@autolensio_team").isConfigured());
        assertThrows(IllegalStateException.class, () -> adapter("", "").post("x"));
    }

    @Test
    void aRefusalKeepsTelegramsReasonButNeverTheToken() {
        server.expect(requestTo(SEND)).andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"ok\":false,\"error_code\":400,\"description\":\"Bad Request: chat not found\"}"));

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> adapter(TOKEN, "-1").post("x"));

        assertTrue(e.getMessage().contains("chat not found"), e.getMessage());
        assertFalse(e.getMessage().contains("SECRET"), e.getMessage());
    }

    @Test
    void aNetworkErrorQuotingTheUrlIsRedacted() {
        server.expect(requestTo(SEND)).andRespond(withException(new IOException("connection reset")));

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> adapter(TOKEN, "-1").post("x"));

        assertFalse(e.getMessage().contains("SECRET"), e.getMessage());
        assertTrue(e.getMessage().contains("connection reset"), e.getMessage());
        assertEquals(null, e.getCause(), "the cause's message holds the full URL");
    }

    @Test
    void sendsALongMessageInPartsBetweenParagraphs() {
        String block = "<b>" + "а".repeat(1500) + "</b>\nред";
        String text = String.join("\n\n", block, block, block, block);
        server.expect(requestTo(SEND)).andRespond(withSuccess());
        server.expect(requestTo(SEND)).andRespond(withSuccess());

        adapter(TOKEN, "-1").post(text);

        server.verify();
        List<String> parts = TelegramBotAdapter.split(text);
        assertEquals(List.of(block + "\n\n" + block, block + "\n\n" + block), parts);
    }

    @Test
    void anOversizedParagraphIsCutBetweenLines() {
        String line = "x".repeat(3000);
        List<String> parts = TelegramBotAdapter.split("intro\n\n" + line + "\n" + line);

        assertEquals(List.of("intro\n\n" + line, line), parts);
        parts.forEach(part -> assertTrue(part.length() <= TelegramBotAdapter.MAX_MESSAGE_LENGTH));
    }

    @Test
    void readsOnlyTheTeamChatsCommandsAndMovesTheOffsetPastEverything() {
        String updates = """
                {"ok":true,"result":[
                  {"update_id":100,"message":{"date":1781000000,"chat":{"id":-1001234},"text":"/Version@autolensio_bot now"}},
                  {"update_id":101,"message":{"date":1781000001,"chat":{"id":-1001234},"text":"hello"}},
                  {"update_id":102,"message":{"date":1781000002,"chat":{"id":555},"text":"/version"}},
                  {"update_id":103,"my_chat_member":{"chat":{"id":-1001234}}}
                ]}""";
        server.expect(requestTo(SEND.replace("sendMessage", "getUpdates?offset=0&timeout=0")))
                .andRespond(withSuccess(updates, MediaType.APPLICATION_JSON));
        server.expect(requestTo(SEND.replace("sendMessage", "getUpdates?offset=104&timeout=0")))
                .andRespond(withSuccess("{\"ok\":true,\"result\":[]}", MediaType.APPLICATION_JSON));
        TelegramBotAdapter adapter = adapter(TOKEN, "-1001234");

        assertEquals(List.of(new TeamChatCommand("version", Instant.ofEpochSecond(1781000000))),
                adapter.fetchNewUpdates());
        assertEquals(List.of(), adapter.fetchNewUpdates());
        server.verify();
    }

    @Test
    void aFailedPollNeverQuotesTheToken() {
        server.expect(requestTo(SEND.replace("sendMessage", "getUpdates?offset=0&timeout=0")))
                .andRespond(withException(new IOException("timeout")));

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> adapter(TOKEN, "-1").fetchNewUpdates());

        assertFalse(e.getMessage().contains("SECRET"), e.getMessage());
    }

    @Test
    void putsTheButtonsUnderTheLastPartOnly() {
        String block = "а".repeat(3000);
        server.expect(requestTo(SEND))
                .andExpect(jsonPath("$.reply_markup").doesNotExist())
                .andRespond(withSuccess());
        server.expect(requestTo(SEND))
                .andExpect(jsonPath("$.reply_markup.inline_keyboard[0][0].text").value("✅ Потърсен · Иван"))
                .andExpect(jsonPath("$.reply_markup.inline_keyboard[0][0].callback_data").value("contacted:u-1"))
                .andExpect(jsonPath("$.reply_markup.inline_keyboard[1][0].callback_data").value("contacted:u-2"))
                .andRespond(withSuccess());

        adapter(TOKEN, "-1").post(block + "\n\n" + block, List.of(
                new TeamChatButton("✅ Потърсен · Иван", "contacted:u-1"),
                new TeamChatButton("✅ Потърсен · Мария", "contacted:u-2")));

        server.verify();
    }

    @Test
    void readsButtonPressesFromTheTeamChatOnly() {
        String updates = """
                {"ok":true,"result":[
                  {"update_id":7,"callback_query":{"id":"cb-1","data":"contacted:u-2",
                    "from":{"id":42,"first_name":"Тихомир","last_name":"Й."},
                    "message":{"message_id":900,"chat":{"id":-1001234},"reply_markup":{"inline_keyboard":[
                      [{"text":"✅ Потърсен · Иван","callback_data":"contacted:u-1"}],
                      [{"text":"✅ Потърсен · Мария","callback_data":"contacted:u-2"}]]}}}},
                  {"update_id":8,"callback_query":{"id":"cb-2","data":"contacted:u-9","from":{"id":43,"username":"ops"},
                    "message":{"message_id":5,"chat":{"id":555}}}}
                ]}""";
        server.expect(requestTo(SEND.replace("sendMessage", "getUpdates?offset=0&timeout=0")))
                .andRespond(withSuccess(updates, MediaType.APPLICATION_JSON));

        assertEquals(List.of(new TeamChatButtonPress("cb-1", "contacted:u-2", "Тихомир Й.", 900, List.of(
                        new TeamChatButton("✅ Потърсен · Иван", "contacted:u-1"),
                        new TeamChatButton("✅ Потърсен · Мария", "contacted:u-2")))),
                adapter(TOKEN, "-1001234").fetchNewUpdates());
    }

    @Test
    void answersAPressAndReplacesTheButtons() {
        server.expect(requestTo(SEND.replace("sendMessage", "answerCallbackQuery")))
                .andExpect(content().json("{\"callback_query_id\":\"cb-1\",\"text\":\"Готово\"}"))
                .andRespond(withSuccess());
        server.expect(requestTo(SEND.replace("sendMessage", "editMessageReplyMarkup")))
                .andExpect(content().json("""
                        {"chat_id":"-1001234","message_id":900,"reply_markup":{"inline_keyboard":[
                          [{"text":"✔ Иван · Тихомир","callback_data":"done:u-1"}]]}}"""))
                .andRespond(withSuccess());
        TelegramBotAdapter adapter = adapter(TOKEN, "-1001234");

        adapter.answerButtonPress("cb-1", "Готово");
        adapter.replaceButtons(900, List.of(new TeamChatButton("✔ Иван · Тихомир", "done:u-1")));

        server.verify();
    }

    @Test
    void aRefusedAnswerNeverQuotesTheToken() {
        server.expect(requestTo(SEND.replace("sendMessage", "answerCallbackQuery")))
                .andRespond(withException(new IOException("https://telegram.test/bot" + TOKEN + "/answerCallbackQuery")));

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> adapter(TOKEN, "-1").answerButtonPress("cb", "x"));

        assertFalse(e.getMessage().contains("SECRET"), e.getMessage());
    }

    @Test
    void parsesCommandNames() {
        assertEquals("version", TelegramBotAdapter.commandName("/version"));
        assertEquals("help", TelegramBotAdapter.commandName("/HELP@some_bot extra"));
        assertEquals(null, TelegramBotAdapter.commandName("version"));
        assertEquals(null, TelegramBotAdapter.commandName("/ "));
        assertEquals(null, TelegramBotAdapter.commandName("/@bot"));
    }

    @Test
    void masksTheTokenInTheLoggedPath() {
        assertEquals("/bot***/sendMessage", TelegramBotAdapter.maskToken("/bot" + TOKEN + "/sendMessage"));
        assertEquals("/other/path", TelegramBotAdapter.maskToken("/other/path"));
    }
}
