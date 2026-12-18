package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.domain.model.system.DeployedVersion;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatButton;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatButtonPress;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatCommand;
import com.autolendio.autolendio_analytics.domain.port.in.admin.TeamStatsUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatInboxPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.WebAppVersionPort;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TeamChatCommandServiceTest {

    private static final Instant STARTED = Instant.parse("2026-12-16T16:41:53Z");
    private static final String SHA = "3f9c2e1a7b4d6e8f0a1b2c3d4e5f6a7b8c9d0e1f";

    private final TeamChatPort teamChat = mock(TeamChatPort.class);
    private final TeamChatInboxPort commands = mock(TeamChatInboxPort.class);
    private final TeamStatsUseCase stats = mock(TeamStatsUseCase.class);
    private final TeamChatContactService contacts = mock(TeamChatContactService.class);
    private final WebAppVersionPort webApps = mock(WebAppVersionPort.class);
    private final AppProperties app = new AppProperties("https://dashboard.autolensio.com", "https://api.autolensio.com",
            "v1", "https://tovar.autolensio.com");

    private TeamChatCommandService service(DeployedVersion apiVersion) {
        return new TeamChatCommandService(teamChat, commands, stats, contacts, webApps, app, "https://github.com/acme/autolensio/",
                apiVersion, STARTED, Clock.fixed(STARTED, ZoneOffset.UTC));
    }

    @BeforeEach
    void configured() {
        when(teamChat.isConfigured()).thenReturn(true);
    }

    @Test
    void versionReportsEveryApp() {
        when(commands.fetchNewUpdates()).thenReturn(List.of(command("version", 30)));
        when(webApps.fetch("https://dashboard.autolensio.com")).thenReturn(Optional.of(
                new DeployedVersion("abcdef0123456789", "Restyle <the> dealer app", Instant.parse("2026-12-16T10:00:00Z"))));
        when(webApps.fetch("https://tovar.autolensio.com")).thenReturn(Optional.empty());

        service(new DeployedVersion(SHA, "Add the Telegram bot", Instant.parse("2026-12-16T16:40:00Z")))
                .handleNewCommands();

        String text = posted();
        assertTrue(text.contains("<b>API</b> · <a href=\"https://github.com/acme/autolensio/commit/" + SHA
                + "\">3f9c2e1</a> · 16.12.2026 18:40\nAdd the Telegram bot\nРаботи от 16.12.2026 18:41"), text);
        assertTrue(text.contains("<b>Дилърско приложение</b> · <a href=\"https://github.com/acme/autolensio/commit/"
                + "abcdef0123456789\">abcdef0</a> · 16.12.2026 12:00\nRestyle &lt;the&gt; dealer app"), text);
        assertTrue(text.contains("<b>Приложение за превозвачи</b> · няма version.json"), text);
        assertTrue(text.endsWith("Ботът работи ✅"), text);
    }

    @Test
    void aLocalBuildIsNotLinked() {
        when(commands.fetchNewUpdates()).thenReturn(List.of(command("version", 30)));
        when(webApps.fetch(anyString())).thenReturn(Optional.of(new DeployedVersion("<script>", "", null)));

        service(new DeployedVersion("local", "", null)).handleNewCommands();

        String text = posted();
        assertTrue(text.contains("<b>API</b> · локален билд\n"), text);
        assertTrue(text.contains("<b>Дилърско приложение</b> · &lt;script"), "an odd commit is shown escaped, not linked");
    }

    @Test
    void helpListsTheCommands() {
        when(commands.fetchNewUpdates()).thenReturn(List.of(command("start", 5)));

        service(null).handleNewCommands();

        assertTrue(posted().contains("/version"));
    }

    @Test
    void ignoresUnknownCommandsAndOnesSentBeforeTheRestart() {
        when(commands.fetchNewUpdates()).thenReturn(List.of(command("deploy", 5), command("version", -60)));

        service(null).handleNewCommands();

        verify(teamChat, never()).post(anyString());
    }

    @Test
    void doesNotPollWithoutTelegram() {
        when(teamChat.isConfigured()).thenReturn(false);

        service(null).handleNewCommands();

        verify(commands, never()).fetchNewUpdates();
    }

    @Test
    void anUnreachableTelegramNeitherThrowsNorStopsLaterPolls() {
        when(commands.fetchNewUpdates())
                .thenThrow(new IllegalStateException("down"))
                .thenReturn(List.of(command("version", 30)));
        TeamChatCommandService service = service(null);

        service.handleNewCommands();
        service.handleNewCommands();

        verify(commands, times(2)).fetchNewUpdates();
        verify(teamChat).post(anyString());
    }

    @Test
    void aFailedReplyDoesNotStopTheOtherCommands() {
        when(commands.fetchNewUpdates()).thenReturn(List.of(command("version", 30), command("help", 31)));
        doThrow(new IllegalStateException("refused")).when(teamChat).post(anyString());

        service(null).handleNewCommands();

        verify(teamChat, times(2)).post(anyString());
    }

    @Test
    void statsRepliesWithTheLastSevenDays() {
        when(commands.fetchNewUpdates()).thenReturn(List.of(command("stats", 5)));
        when(stats.recentStats()).thenReturn("<b>Последните 7 дни</b>");

        service(null).handleNewCommands();

        verify(teamChat).post("<b>Последните 7 дни</b>");
    }

    @Test
    void helpNamesTheStatsCommandAndTheButton() {
        assertTrue(TeamChatCommandService.HELP.contains("/stats"));
        assertTrue(TeamChatCommandService.HELP.contains("✅ Потърсен"));
    }

    @Test
    void aPressIsAnsweredAndItsButtonReplaced() {
        TeamChatButton ivan = new TeamChatButton("✅ Потърсен · Иван", "contacted:u-1");
        TeamChatButton maria = new TeamChatButton("✅ Потърсен · Мария", "contacted:u-2");
        TeamChatButton done = new TeamChatButton("✔ Мария · Тихомир", "done:u-2");
        when(commands.fetchNewUpdates()).thenReturn(List.of(
                new TeamChatButtonPress("cb-1", "contacted:u-2", "Тихомир", 900, List.of(ivan, maria))));
        when(contacts.press("contacted:u-2", "Тихомир"))
                .thenReturn(new TeamChatContactService.Outcome("✅ Мария е отбелязана", done));

        service(null).handleNewCommands();

        verify(commands).answerButtonPress("cb-1", "✅ Мария е отбелязана");
        verify(commands).replaceButtons(900, List.of(ivan, done));
    }

    @Test
    void twoPressesUnderOneMessageInOnePollKeepBothChanges() {
        TeamChatButton ivan = new TeamChatButton("✅ Потърсен · Иван", "contacted:u-1");
        TeamChatButton maria = new TeamChatButton("✅ Потърсен · Мария", "contacted:u-2");
        TeamChatButton ivanDone = new TeamChatButton("✔ Иван", "done:u-1");
        TeamChatButton mariaDone = new TeamChatButton("✔ Мария", "done:u-2");
        when(commands.fetchNewUpdates()).thenReturn(List.of(
                new TeamChatButtonPress("cb-1", "contacted:u-1", "А", 900, List.of(ivan, maria)),
                new TeamChatButtonPress("cb-2", "contacted:u-2", "Б", 900, List.of(ivan, maria))));
        when(contacts.press("contacted:u-1", "А")).thenReturn(new TeamChatContactService.Outcome("ok", ivanDone));
        when(contacts.press("contacted:u-2", "Б")).thenReturn(new TeamChatContactService.Outcome("ok", mariaDone));

        service(null).handleNewCommands();

        verify(commands).replaceButtons(900, List.of(ivanDone, maria));
        verify(commands).replaceButtons(900, List.of(ivanDone, mariaDone));
    }

    @Test
    void aPressThatChangesNothingLeavesTheButtonsAndAnExpiredAnswerIsNoProblem() {
        when(commands.fetchNewUpdates()).thenReturn(List.of(
                new TeamChatButtonPress("cb-1", "done:u-1", "А", 900, List.of())));
        when(contacts.press("done:u-1", "А")).thenReturn(new TeamChatContactService.Outcome("Вече е отбелязан.", null));
        doThrow(new IllegalStateException("query is too old")).when(commands).answerButtonPress(anyString(), anyString());

        service(null).handleNewCommands();

        verify(commands, never()).replaceButtons(anyLong(), org.mockito.ArgumentMatchers.anyList());
    }

    @Test
    void aFailedRecordingIsToldToThePresser() {
        when(commands.fetchNewUpdates()).thenReturn(List.of(
                new TeamChatButtonPress("cb-1", "contacted:u-1", "А", 900, List.of())));
        when(contacts.press("contacted:u-1", "А")).thenThrow(new IllegalStateException("db down"));

        service(null).handleNewCommands();

        verify(commands).answerButtonPress(eq("cb-1"), org.mockito.ArgumentMatchers.contains("Не успях"));
    }

    private static TeamChatCommand command(String name, long secondsAfterStart) {
        return new TeamChatCommand(name, STARTED.plusSeconds(secondsAfterStart));
    }

    private String posted() {
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(teamChat).post(text.capture());
        return text.getValue();
    }
}
