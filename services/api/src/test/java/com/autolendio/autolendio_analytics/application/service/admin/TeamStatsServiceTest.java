package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.admin.TeamStats;
import com.autolendio.autolendio_analytics.domain.port.out.admin.TeamStatsQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatPort;
import com.autolendio.autolendio_analytics.infrastructure.security.SecurityProperties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TeamStatsServiceTest {

    /** Monday 21 December, 09:05 in Sofia (UTC+2). */
    private static final Clock MONDAY = Clock.fixed(Instant.parse("2026-12-21T07:05:00Z"), ZoneOffset.UTC);
    private static final Set<String> ADMINS = Set.of("admin@autolensio.com");

    private final TeamStatsQueryPort query = mock(TeamStatsQueryPort.class);
    private final TeamChatPort teamChat = mock(TeamChatPort.class);
    private final TeamStatsService service = new TeamStatsService(query, teamChat, new SecurityProperties(ADMINS), MONDAY);

    @Test
    void mondayPostsLastWeekAgainstTheWeekBefore() {
        when(teamChat.isConfigured()).thenReturn(true);
        // Monday 14th to Monday 21st, 00:00 Sofia = 22:00 UTC the day before.
        Instant lastMonday = Instant.parse("2026-12-13T22:00:00Z");
        Instant thisMonday = Instant.parse("2026-12-20T22:00:00Z");
        Instant mondayBefore = Instant.parse("2026-12-06T22:00:00Z");
        when(query.count(lastMonday, thisMonday, TeamDigestService.SOFIA, ADMINS)).thenReturn(
                new TeamStats(3, 2, 4, 12, 4, 3, 48, 6, 12, 7, 15, 3, 4, 9, 0, 7, 4));
        when(query.count(mondayBefore, lastMonday, TeamDigestService.SOFIA, ADMINS)).thenReturn(
                new TeamStats(2, 1, 3, 0, 0, 1, 30, 5, 0, 4, 6, 1, 2, 5, 1, 4, 2));

        service.sendWeeklyStats();

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(teamChat).post(text.capture());
        String posted = text.getValue();
        assertTrue(posted.startsWith("<b>Седмичен отчет · 14.12 – 20.12.2026</b>\n<i>В скоби: предходната седмица.</i>"),
                posted);
        assertTrue(posted.contains("Нови: <b>5</b> (3) · 3 автокъщи, 2 превозвача"), posted);
        assertTrue(posted.contains("Потвърдили имейла: 4 от 5"), posted);
        assertTrue(posted.contains("Влизали от 14.12 00:00 насам: 12 автокъщи, 4 превозвача"), posted);
        assertTrue(posted.contains("Справки за модели: <b>48</b> (30) от 6 автокъщи"), posted);
        assertTrue(posted.contains("Заявки от автокъщи: <b>7</b> (4) · 15 коли"), posted);
        assertTrue(posted.contains("Превозвачи поискаха контакт на автокъща: <b>9</b> (5)"), posted);
        assertTrue(posted.contains("Автокъщи поискаха контакт на превозвач: 0 (1)"), posted);
        assertTrue(posted.contains("Нови заявки за оценка: 11 (6) · 7 продават, 4 купуват"), posted);
    }

    @Test
    void statsCoverTheLastSevenDaysUpToNow() {
        Instant now = MONDAY.instant();
        when(query.count(now.minusSeconds(7 * 86400), now, TeamDigestService.SOFIA, ADMINS)).thenReturn(
                new TeamStats(1, 0, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
        when(query.count(now.minusSeconds(14 * 86400), now.minusSeconds(7 * 86400), TeamDigestService.SOFIA, ADMINS))
                .thenReturn(new TeamStats(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));

        String text = service.recentStats();

        assertTrue(text.startsWith("<b>Последните 7 дни · до 21.12 09:05</b>\n<i>В скоби: предходните 7 дни.</i>"), text);
        assertTrue(text.contains("Нови: <b>1</b> (0) · 1 автокъща\n"), text);
        assertTrue(text.contains("Справки за модели: <b>0</b> (0)\n"), "no \"from 0 dealers\": " + text);
        assertTrue(text.contains("Нови заявки за оценка: 0 (0)"), text);
    }

    @Test
    void postsNothingWithoutTelegram() {
        when(teamChat.isConfigured()).thenReturn(false);

        service.sendWeeklyStats();

        verifyNoInteractions(query);
        verify(teamChat, never()).post(anyString());
    }
}
