package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.system.ScraperState;
import com.autolendio.autolendio_analytics.domain.port.out.system.ScraperMetricsPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TeamAlertServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T05:30:00Z");

    private final TeamChatPort teamChat = mock(TeamChatPort.class);
    private final ScraperMetricsPort scraper = mock(ScraperMetricsPort.class);
    private final MutableClock clock = new MutableClock(NOW);
    private final TeamAlertService service = new TeamAlertService(teamChat, scraper,
            Duration.ofHours(6), Duration.ofMinutes(30), Duration.ofHours(30), clock);

    @BeforeEach
    void configured() {
        when(teamChat.isConfigured()).thenReturn(true);
    }

    @Test
    void aFailedJobIsPostedOncePerCooldown() {
        service.jobFailed("TeamDigestJob.sendDailyDigest", new IllegalStateException("db <down>"), "abc123");
        clock.advance(Duration.ofHours(1));
        service.jobFailed("TeamDigestJob.sendDailyDigest", new IllegalStateException("again"), "def456");
        service.jobFailed("GovDataJob.ingest", new RuntimeException(), null);

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(teamChat, times(2)).post(text.capture());
        assertEquals("🔴 <b>Задача се провали</b>\n<code>TeamDigestJob.sendDailyDigest</code>\n"
                + "IllegalStateException: db &lt;down&gt;\ntrace <code>abc123</code>", text.getAllValues().get(0));
        assertEquals("🔴 <b>Задача се провали</b>\n<code>GovDataJob.ingest</code>\nRuntimeException",
                text.getAllValues().get(1));
    }

    @Test
    void anAlertThatCannotBeSentNeverThrows() {
        doThrow(new IllegalStateException("telegram down")).when(teamChat).post(anyString());

        service.jobFailed("X.y", new RuntimeException("boom"), null);
    }

    @Test
    void serverErrorsArePostedInBatchesNoMoreThanOncePerCooldown() {
        service.serverError("POST", "/api/transport/loads", 500, "t1");
        service.serverError("POST", "/api/transport/loads", 500, "t2");
        service.serverError("GET", "/api/admin/scraper/run", 502, "t3");

        service.postServerErrors();

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(teamChat).post(text.capture());
        assertTrue(text.getValue().startsWith("⚠️ <b>3 грешки в API</b> от 07:30 насам"), text.getValue());
        assertTrue(text.getValue().contains("<code>POST /api/transport/loads</code> · 500 × 2 · trace <code>t2</code>"),
                text.getValue());
        assertTrue(text.getValue().contains("<code>GET /api/admin/scraper/run</code> · 502 × 1"), text.getValue());

        clock.advance(Duration.ofMinutes(10));
        service.serverError("GET", "/api/dashboard", 500, "t4");
        service.postServerErrors();
        verify(teamChat, times(1)).post(anyString());

        clock.advance(Duration.ofMinutes(25));
        service.postServerErrors();
        verify(teamChat, times(2)).post(text.capture());
        assertTrue(text.getValue().startsWith("⚠️ <b>1 грешка в API</b> от 07:40 насам"), "kept adding up: " + text.getValue());
    }

    @Test
    void manyDifferentAddressesAreSummedPastTheLimit() {
        for (int i = 0; i < TeamAlertService.MAX_ERROR_LINES + 3; i++) {
            service.serverError("GET", "/api/x/" + i, 500, null);
        }

        service.postServerErrors();

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(teamChat).post(text.capture());
        assertTrue(text.getValue().contains("…и още 3 по други адреси"), text.getValue());
    }

    @Test
    void nothingToPostWithoutErrors() {
        service.postServerErrors();

        verify(teamChat, never()).post(anyString());
    }

    @Test
    void aHealthyScraperIsNotReported() {
        when(scraper.fetchState()).thenReturn(state(true, "2026-12-15T21:25:00+02:00", "2026-12-15T23:20:00+02:00", true, null));

        service.checkScraper();

        verify(teamChat, never()).post(anyString());
    }

    @Test
    void anUnreachableScraperIsReported() {
        when(scraper.fetchState()).thenReturn(state(false, null, null, false, null));

        service.checkScraper();

        verify(teamChat).post("🔴 <b>Скрейпър</b>\nНе отговаря.\n<i>Без нови обхождания пазарните данни остаряват.</i>");
    }

    @Test
    void aFailedLastRunIsReportedWithItsError() {
        List<String> problems = service.scraperProblems(
                state(true, "2026-12-15T21:25:00+02:00", "2026-12-15T21:40:00+02:00", false, "mobile.bg <503>"), NOW);

        assertEquals(List.of("Последното обхождане (15.12 21:25) се провали: mobile.bg &lt;503&gt;"), problems);
    }

    @Test
    void noFinishedRunForTooLongIsReported() {
        List<String> problems = service.scraperProblems(
                state(true, "2026-12-13T21:25:00+02:00", "2026-12-13T23:10:00+02:00", true, null), NOW);

        assertEquals(List.of("Няма ново обхождане от 13.12 23:10 (преди 56 ч)."), problems);
    }

    @Test
    void aNaiveTimeIsReadInTheServersZone() {
        String naive = NOW.minus(Duration.ofHours(2)).atZone(ZoneId.systemDefault()).toLocalDateTime().toString();

        assertEquals(List.of(), service.scraperProblems(state(true, naive, naive, true, null), NOW));
    }

    private static ScraperState state(boolean healthy, String start, String end, boolean success, String error) {
        return new ScraperState(healthy, new ScraperState.LastRun(null, end, error, start, success),
                new ScraperState.LifetimeStats(0, 0, 0, 0), null, List.of(), Map.of());
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(now, zone);
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
