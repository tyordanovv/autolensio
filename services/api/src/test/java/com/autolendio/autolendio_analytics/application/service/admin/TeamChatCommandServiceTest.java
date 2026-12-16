package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.domain.model.system.DeployedVersion;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatCommand;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatCommandPort;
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
import static org.mockito.ArgumentMatchers.anyString;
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
    private final TeamChatCommandPort commands = mock(TeamChatCommandPort.class);
    private final WebAppVersionPort webApps = mock(WebAppVersionPort.class);
    private final AppProperties app = new AppProperties("https://dashboard.autolensio.com", "https://api.autolensio.com",
            "v1", "https://tovar.autolensio.com");

    private TeamChatCommandService service(DeployedVersion apiVersion) {
        return new TeamChatCommandService(teamChat, commands, webApps, app, "https://github.com/acme/autolensio/",
                apiVersion, STARTED, Clock.fixed(STARTED, ZoneOffset.UTC));
    }

    @BeforeEach
    void configured() {
        when(teamChat.isConfigured()).thenReturn(true);
    }

    @Test
    void versionReportsEveryApp() {
        when(commands.fetchNewCommands()).thenReturn(List.of(command("version", 30)));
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
        when(commands.fetchNewCommands()).thenReturn(List.of(command("version", 30)));
        when(webApps.fetch(anyString())).thenReturn(Optional.of(new DeployedVersion("<script>", "", null)));

        service(new DeployedVersion("local", "", null)).handleNewCommands();

        String text = posted();
        assertTrue(text.contains("<b>API</b> · локален билд\n"), text);
        assertTrue(text.contains("<b>Дилърско приложение</b> · &lt;script"), "an odd commit is shown escaped, not linked");
    }

    @Test
    void helpListsTheCommands() {
        when(commands.fetchNewCommands()).thenReturn(List.of(command("start", 5)));

        service(null).handleNewCommands();

        assertTrue(posted().contains("/version"));
    }

    @Test
    void ignoresUnknownCommandsAndOnesSentBeforeTheRestart() {
        when(commands.fetchNewCommands()).thenReturn(List.of(command("stats", 5), command("version", -60)));

        service(null).handleNewCommands();

        verify(teamChat, never()).post(anyString());
    }

    @Test
    void doesNotPollWithoutTelegram() {
        when(teamChat.isConfigured()).thenReturn(false);

        service(null).handleNewCommands();

        verify(commands, never()).fetchNewCommands();
    }

    @Test
    void anUnreachableTelegramNeitherThrowsNorStopsLaterPolls() {
        when(commands.fetchNewCommands())
                .thenThrow(new IllegalStateException("down"))
                .thenReturn(List.of(command("version", 30)));
        TeamChatCommandService service = service(null);

        service.handleNewCommands();
        service.handleNewCommands();

        verify(commands, times(2)).fetchNewCommands();
        verify(teamChat).post(anyString());
    }

    @Test
    void aFailedReplyDoesNotStopTheOtherCommands() {
        when(commands.fetchNewCommands()).thenReturn(List.of(command("version", 30), command("help", 31)));
        doThrow(new IllegalStateException("refused")).when(teamChat).post(anyString());

        service(null).handleNewCommands();

        verify(teamChat, times(2)).post(anyString());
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
