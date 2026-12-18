package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.admin.TeamStats;
import com.autolendio.autolendio_analytics.domain.port.in.admin.TeamStatsUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.admin.TeamStatsQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatPort;
import com.autolendio.autolendio_analytics.infrastructure.security.SecurityProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.autolendio.autolendio_analytics.application.service.admin.TeamDigestService.SOFIA;

/**
 * The numbers the strategy says to decide on, in the team chat: every Monday for the week before, and on
 * {@code /stats} for the last seven days. Each figure is shown with the one for the period before in brackets,
 * except "who came back", which {@code users.last_seen_at} can only answer for now.
 */
@Service
@Slf4j
public class TeamStatsService implements TeamStatsUseCase {

    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("dd.MM");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(SOFIA);
    private static final Duration WEEK = Duration.ofDays(7);

    private final TeamStatsQueryPort statsQueryPort;
    private final TeamChatPort teamChat;
    private final SecurityProperties securityProperties;
    private final Clock clock;

    @Autowired
    public TeamStatsService(TeamStatsQueryPort statsQueryPort, TeamChatPort teamChat,
                            SecurityProperties securityProperties) {
        this(statsQueryPort, teamChat, securityProperties, Clock.systemUTC());
    }

    TeamStatsService(TeamStatsQueryPort statsQueryPort, TeamChatPort teamChat,
                     SecurityProperties securityProperties, Clock clock) {
        this.statsQueryPort = statsQueryPort;
        this.teamChat = teamChat;
        this.securityProperties = securityProperties;
        this.clock = clock;
    }

    @Override
    public void sendWeeklyStats() {
        if (!teamChat.isConfigured()) {
            log.info("Weekly team stats skipped: Telegram is not configured");
            return;
        }
        LocalDate thisMonday = LocalDate.now(clock.withZone(SOFIA)).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate lastMonday = thisMonday.minusWeeks(1);
        String title = "Седмичен отчет · " + DAY_MONTH.format(lastMonday) + " – " + DAY.format(thisMonday.minusDays(1));
        teamChat.post(report(title,
                lastMonday.atStartOfDay(SOFIA).toInstant(),
                thisMonday.atStartOfDay(SOFIA).toInstant(),
                lastMonday.minusWeeks(1).atStartOfDay(SOFIA).toInstant(),
                "предходната седмица"));
        log.info("Weekly team stats posted: week={}", lastMonday);
    }

    @Override
    public String recentStats() {
        Instant now = clock.instant();
        return report("Последните 7 дни · до " + WHEN.format(now), now.minus(WEEK), now, now.minus(WEEK).minus(WEEK),
                "предходните 7 дни");
    }

    private String report(String title, Instant from, Instant to, Instant previousFrom, String previousLabel) {
        Set<String> admins = securityProperties.adminEmails() == null ? Set.of() : securityProperties.adminEmails();
        TeamStats now = statsQueryPort.count(from, to, SOFIA, admins);
        TeamStats before = statsQueryPort.count(previousFrom, from, SOFIA, admins);

        List<String> lines = new ArrayList<>();
        lines.add("<b>" + title + "</b>\n<i>В скоби: " + previousLabel + ".</i>");

        lines.add("<b>Профили</b>\n"
                + "Нови: <b>" + now.registered() + "</b> (" + before.registered() + ")"
                + split(dealers(now.dealersRegistered()), carriers(now.carriersRegistered())) + "\n"
                + "Потвърдили имейла: " + now.registeredVerified() + " от " + now.registered() + "\n"
                + "Влизали от " + WHEN.format(from) + " насам: "
                + dealers(now.dealersActive()) + ", " + carriers(now.carriersActive()) + "\n"
                + "Потърсени от нас: " + now.contacted() + " (" + before.contacted() + ")");

        lines.add("<b>Анализи</b>\n"
                + "Справки за модели: <b>" + now.analyticsQueries() + "</b> (" + before.analyticsQueries() + ")"
                + (now.analyticsQueries() > 0 ? " от " + dealers(now.analyticsUsers()) : "") + "\n"
                + "Коли, добавени в Гаража: " + now.garageCarsAdded() + " (" + before.garageCarsAdded() + ")");

        lines.add("<b>Превоз</b>\n"
                + "Заявки от автокъщи: <b>" + now.loadsPosted() + "</b> (" + before.loadsPosted() + ")"
                + (now.loadsPosted() > 0 ? " · " + cars(now.loadCarsPosted()) : "") + "\n"
                + "Приключени с „Намерих превоз“: " + now.loadsClosed() + " (" + before.loadsClosed() + ")\n"
                + "Курсове от превозвачи: " + now.tripsPosted() + " (" + before.tripsPosted() + ")\n"
                + "Превозвачи поискаха контакт на автокъща: <b>" + now.carrierRevealsOfDealers() + "</b> ("
                + before.carrierRevealsOfDealers() + ")\n"
                + "Автокъщи поискаха контакт на превозвач: " + now.dealerRevealsOfCarriers() + " ("
                + before.dealerRevealsOfCarriers() + ")");

        long leads = now.consumerSellLeads() + now.consumerBuyLeads();
        lines.add("<b>Сайт</b>\n"
                + "Нови заявки за оценка: " + leads + " (" + (before.consumerSellLeads() + before.consumerBuyLeads()) + ")"
                + (leads > 0 ? " · " + now.consumerSellLeads() + " продават, " + now.consumerBuyLeads() + " купуват" : ""));

        return String.join("\n\n", lines);
    }

    /** " · 3 автокъщи, 2 превозвача", leaving out a zero; empty when both are. */
    private static String split(String dealers, String carriers) {
        List<String> parts = new ArrayList<>();
        if (!dealers.startsWith("0 ")) {
            parts.add(dealers);
        }
        if (!carriers.startsWith("0 ")) {
            parts.add(carriers);
        }
        return parts.isEmpty() ? "" : " · " + String.join(", ", parts);
    }

    static String dealers(long n) {
        return n + (n == 1 ? " автокъща" : " автокъщи");
    }

    static String carriers(long n) {
        return n + (n == 1 ? " превозвач" : " превозвача");
    }

    private static String cars(long n) {
        return n + (n == 1 ? " кола" : " коли");
    }
}
