package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.system.ScraperState;
import com.autolendio.autolendio_analytics.domain.port.in.admin.TeamAlertUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.system.ScraperMetricsPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.autolendio.autolendio_analytics.application.service.admin.TeamDigestService.SOFIA;
import static com.autolendio.autolendio_analytics.application.service.admin.TeamDigestService.escape;

/**
 * Failure alerts for the team chat: a cron job that threw, requests answered with 5xx, and a scraper that is down,
 * failed its last run or has not finished one in too long.
 *
 * <p>Everything is kept in memory, so a restart forgets what was already reported; the cooldowns only stop a
 * failure that repeats from flooding the chat. The scraper is checked once each morning rather than watched:
 * nobody acts on a failed nightly run at midnight, and a daily check needs no memory to survive a deploy.
 */
@Service
@Slf4j
public class TeamAlertService implements TeamAlertUseCase {

    /** Distinct "method path status" lines kept between two posts; beyond this, 5xx are only counted. */
    static final int MAX_ERROR_LINES = 15;
    private static final int MAX_ERROR_TEXT = 300;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(SOFIA);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(SOFIA);

    private final TeamChatPort teamChat;
    private final ScraperMetricsPort scraper;
    private final Duration jobFailureCooldown;
    private final Duration serverErrorCooldown;
    private final Duration scraperStaleAfter;
    private final Clock clock;

    private final Map<String, Instant> lastJobAlert = new ConcurrentHashMap<>();
    private final Object errorsLock = new Object();
    private final Map<String, ErrorLine> errors = new LinkedHashMap<>();
    private long uncountedErrors;
    private Instant errorsSince;
    private Instant lastErrorPost;

    @Autowired
    public TeamAlertService(TeamChatPort teamChat,
                            ScraperMetricsPort scraper,
                            @Value("${app.team-alerts.job-failure-cooldown:6h}") Duration jobFailureCooldown,
                            @Value("${app.team-alerts.server-error-cooldown:30m}") Duration serverErrorCooldown,
                            @Value("${app.team-alerts.scraper-stale-after:30h}") Duration scraperStaleAfter) {
        this(teamChat, scraper, jobFailureCooldown, serverErrorCooldown, scraperStaleAfter, Clock.systemUTC());
    }

    TeamAlertService(TeamChatPort teamChat, ScraperMetricsPort scraper, Duration jobFailureCooldown,
                     Duration serverErrorCooldown, Duration scraperStaleAfter, Clock clock) {
        this.teamChat = teamChat;
        this.scraper = scraper;
        this.jobFailureCooldown = jobFailureCooldown;
        this.serverErrorCooldown = serverErrorCooldown;
        this.scraperStaleAfter = scraperStaleAfter;
        this.clock = clock;
    }

    @Override
    public void jobFailed(String job, Throwable failure, String traceId) {
        try {
            if (!teamChat.isConfigured()) {
                return;
            }
            Instant now = clock.instant();
            Instant last = lastJobAlert.get(job);
            if (last != null && now.isBefore(last.plus(jobFailureCooldown))) {
                return;
            }
            lastJobAlert.put(job, now);
            teamChat.post("🔴 <b>Задача се провали</b>\n<code>" + escape(job) + "</code>\n"
                    + escape(abbreviate(describe(failure))) + traceLine(traceId));
        } catch (RuntimeException e) {
            log.warn("Team alert failed: kind=job job={} error={}", job, e.getMessage());
        }
    }

    @Override
    public void serverError(String method, String path, int status, String traceId) {
        String key = method + " " + path + " " + status;
        synchronized (errorsLock) {
            if (errorsSince == null) {
                errorsSince = clock.instant();
            }
            ErrorLine line = errors.get(key);
            if (line != null) {
                line.count++;
                line.traceId = traceId;
            } else if (errors.size() < MAX_ERROR_LINES) {
                errors.put(key, new ErrorLine(method, path, status, traceId));
            } else {
                uncountedErrors++;
            }
        }
    }

    @Override
    public void postServerErrors() {
        List<ErrorLine> lines;
        long others;
        Instant since;
        synchronized (errorsLock) {
            if (errors.isEmpty()) {
                return;
            }
            if (!teamChat.isConfigured()) {
                clearErrors();
                return;
            }
            Instant now = clock.instant();
            if (lastErrorPost != null && now.isBefore(lastErrorPost.plus(serverErrorCooldown))) {
                return;
            }
            lines = new ArrayList<>(errors.values());
            others = uncountedErrors;
            since = errorsSince;
            lastErrorPost = now;
            clearErrors();
        }
        long total = others + lines.stream().mapToLong(line -> line.count).sum();
        StringBuilder text = new StringBuilder("⚠️ <b>").append(total).append(total == 1 ? " грешка" : " грешки")
                .append(" в API</b> от ").append(TIME.format(since)).append(" насам");
        for (ErrorLine line : lines) {
            text.append("\n<code>").append(escape(line.method)).append(' ').append(escape(line.path)).append("</code> · ")
                    .append(line.status).append(" × ").append(line.count);
            if (line.traceId != null) {
                text.append(" · trace <code>").append(escape(line.traceId)).append("</code>");
            }
        }
        if (others > 0) {
            text.append("\n…и още ").append(others).append(" по други адреси");
        }
        text.append("\n<i>В логовете: journalctl -u javaapp | grep &lt;trace&gt;</i>");
        try {
            teamChat.post(text.toString());
        } catch (RuntimeException e) {
            log.warn("Team alert failed: kind=server-errors count={} error={}", total, e.getMessage());
        }
    }

    private void clearErrors() {
        errors.clear();
        uncountedErrors = 0;
        errorsSince = null;
    }

    @Override
    public void checkScraper() {
        if (!teamChat.isConfigured()) {
            return;
        }
        List<String> problems = scraperProblems(scraper.fetchState(), clock.instant());
        if (problems.isEmpty()) {
            log.info("Scraper check: healthy");
            return;
        }
        log.warn("Scraper check: {}", String.join(" / ", problems));
        teamChat.post("🔴 <b>Скрейпър</b>\n" + String.join("\n", problems)
                + "\n<i>Без нови обхождания пазарните данни остаряват.</i>");
    }

    List<String> scraperProblems(ScraperState state, Instant now) {
        if (state == null || !state.healthy()) {
            return List.of("Не отговаря.");
        }
        ScraperState.LastRun run = state.lastRun();
        Instant started = run == null ? null : parse(run.start());
        if (started == null) {
            return List.of("Няма данни за последно обхождане.");
        }
        List<String> problems = new ArrayList<>();
        if (!run.success()) {
            String error = run.error() == null || run.error().isBlank() ? "" : ": " + escape(abbreviate(run.error()));
            problems.add("Последното обхождане (" + WHEN.format(started) + ") се провали" + error);
        }
        Instant finished = parse(run.end());
        Instant last = finished != null ? finished : started;
        if (last.isBefore(now.minus(scraperStaleAfter))) {
            long hours = Duration.between(last, now).toHours();
            problems.add("Няма ново обхождане от " + WHEN.format(last) + " (преди " + hours + " ч).");
        }
        return problems;
    }

    /**
     * The scraper writes its times both with an offset and naive; naive is the server's zone, where it runs
     * (the same reading as {@code ScraperRunService}). Unreadable is null.
     */
    private static Instant parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(raw).toInstant();
        } catch (DateTimeParseException ignored) {
            // naive below
        }
        try {
            return LocalDateTime.parse(raw).atZone(ZoneId.systemDefault()).toInstant();
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String describe(Throwable failure) {
        String message = failure.getMessage();
        return failure.getClass().getSimpleName() + (message == null || message.isBlank() ? "" : ": " + message);
    }

    private static String abbreviate(String text) {
        return text.length() <= MAX_ERROR_TEXT ? text : text.substring(0, MAX_ERROR_TEXT) + "…";
    }

    private static String traceLine(String traceId) {
        return traceId == null || traceId.isBlank() ? "" : "\ntrace <code>" + escape(traceId) + "</code>";
    }

    private static final class ErrorLine {
        private final String method;
        private final String path;
        private final int status;
        private String traceId;
        private long count = 1;

        private ErrorLine(String method, String path, int status, String traceId) {
            this.method = method;
            this.path = path;
            this.status = status;
            this.traceId = traceId;
        }
    }
}
