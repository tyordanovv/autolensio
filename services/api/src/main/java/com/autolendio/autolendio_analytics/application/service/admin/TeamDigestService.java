package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.crm.CrmContactSummary;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatButton;
import com.autolendio.autolendio_analytics.domain.port.in.admin.SendTeamDigestUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.admin.CrmNoteQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatPort;
import com.autolendio.autolendio_analytics.infrastructure.security.SecurityProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Builds the morning digest for the team's Telegram channel.
 *
 * <p>"To contact" means an account created in the last {@code app.team-digest.contact-window-days} whose CRM
 * notes carry no contact date ({@code crm.md}): logging the call in the admin panel is what takes someone off
 * the list, and so is the "✅ Потърсен" button under the digest, one per account ({@link TeamChatContactService}).
 * Days are Sofia calendar days and only finished ones count, so someone who registers at 08:00 shows
 * up in tomorrow's digest, under "yesterday". Admin accounts are left out of both the count and the list.
 */
@Service
@Slf4j
public class TeamDigestService implements SendTeamDigestUseCase {

    static final ZoneId SOFIA = ZoneId.of("Europe/Sofia");
    /** Buttons under one digest; a longer list still names everyone, and the rest are marked in the admin panel. */
    static final int MAX_BUTTONS = 40;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("dd.MM");

    private final UserQueryPort userQueryPort;
    private final CrmNoteQueryPort crmNoteQueryPort;
    private final TeamChatPort teamChat;
    private final SecurityProperties securityProperties;
    private final int contactWindowDays;
    private final Clock clock;

    @Autowired
    public TeamDigestService(UserQueryPort userQueryPort,
                             CrmNoteQueryPort crmNoteQueryPort,
                             TeamChatPort teamChat,
                             SecurityProperties securityProperties,
                             @Value("${app.team-digest.contact-window-days:14}") int contactWindowDays) {
        this(userQueryPort, crmNoteQueryPort, teamChat, securityProperties, contactWindowDays, Clock.systemUTC());
    }

    TeamDigestService(UserQueryPort userQueryPort,
                      CrmNoteQueryPort crmNoteQueryPort,
                      TeamChatPort teamChat,
                      SecurityProperties securityProperties,
                      int contactWindowDays,
                      Clock clock) {
        this.userQueryPort = userQueryPort;
        this.crmNoteQueryPort = crmNoteQueryPort;
        this.teamChat = teamChat;
        this.securityProperties = securityProperties;
        this.contactWindowDays = Math.max(1, contactWindowDays);
        this.clock = clock;
    }

    @Override
    public void sendDailyDigest() {
        if (!teamChat.isConfigured()) {
            log.info("Team digest skipped: Telegram is not configured");
            return;
        }
        LocalDate today = LocalDate.now(clock.withZone(SOFIA));
        LocalDate yesterday = today.minusDays(1);
        Instant todayStart = today.atStartOfDay(SOFIA).toInstant();
        Instant yesterdayStart = yesterday.atStartOfDay(SOFIA).toInstant();
        Instant windowStart = today.minusDays(contactWindowDays).atStartOfDay(SOFIA).toInstant();

        List<User> recent = userQueryPort.findCreatedBetween(windowStart, todayStart).stream()
                .filter(user -> !securityProperties.isAdmin(user.getEmail().value()))
                .toList();
        List<User> registeredYesterday = recent.stream()
                .filter(user -> !user.getCreatedAt().isBefore(yesterdayStart))
                .toList();
        Map<String, CrmContactSummary> crm = crmNoteQueryPort.summarizeAll().stream()
                .collect(Collectors.toMap(CrmContactSummary::userId, Function.identity()));
        List<User> toContact = recent.stream()
                .filter(user -> {
                    CrmContactSummary summary = crm.get(user.getId().value());
                    return summary == null || summary.lastContactedOn() == null;
                })
                .toList();

        if (registeredYesterday.isEmpty() && toContact.isEmpty()) {
            log.info("Team digest skipped: no registrations yesterday and nobody to contact");
            return;
        }
        List<TeamChatButton> buttons = toContact.stream()
                .limit(MAX_BUTTONS)
                .map(TeamChatContactService::button)
                .flatMap(Optional::stream)
                .toList();
        teamChat.post(compose(today, yesterday, yesterdayStart, registeredYesterday, toContact, crm), buttons);
        log.info("Team digest posted: registeredYesterday={} toContact={}", registeredYesterday.size(), toContact.size());
    }

    private String compose(LocalDate today, LocalDate yesterday, Instant yesterdayStart,
                           List<User> registeredYesterday, List<User> toContact, Map<String, CrmContactSummary> crm) {
        StringBuilder text = new StringBuilder()
                .append("<b>Дневен отчет · ").append(DAY.format(today)).append("</b>\n\n")
                .append("Регистрации вчера (").append(DAY_MONTH.format(yesterday)).append("): <b>")
                .append(registeredYesterday.size()).append("</b>")
                .append(breakdown(registeredYesterday));

        if (toContact.isEmpty()) {
            text.append("\n\nВсички нови профили от последните ").append(contactWindowDays)
                    .append(" дни са потърсени.");
            return text.toString();
        }
        text.append("\n\n<b>За контакт: ").append(toContact.size()).append("</b>\n")
                .append("Нови профили от последните ").append(contactWindowDays)
                .append(" дни без отбелязан контакт в CRM. След разговора натиснете „✅ Потърсен“ под отчета")
                .append(" (или го запишете в админ панела) и профилът отпада от списъка.");
        if (toContact.size() > MAX_BUTTONS) {
            text.append(" Бутони има за първите ").append(MAX_BUTTONS).append(".");
        }
        for (User user : toContact) {
            boolean isNew = !user.getCreatedAt().isBefore(yesterdayStart);
            text.append("\n\n").append(describe(user, isNew, today, crm.get(user.getId().value())));
        }
        return text.toString();
    }

    private static String breakdown(List<User> users) {
        if (users.isEmpty()) {
            return "";
        }
        long carriers = users.stream().filter(User::isCarrier).count();
        long dealers = users.size() - carriers;
        List<String> parts = new ArrayList<>();
        if (dealers > 0) {
            parts.add(dealers + (dealers == 1 ? " автокъща" : " автокъщи"));
        }
        if (carriers > 0) {
            parts.add(carriers + (carriers == 1 ? " превозвач" : " превозвача"));
        }
        return " · " + String.join(", ", parts);
    }

    /** Three lines, no tag spanning a line break (the Telegram adapter may split the message between them). */
    private static String describe(User user, boolean isNew, LocalDate today, CrmContactSummary crm) {
        List<String> who = new ArrayList<>();
        who.add((isNew ? "🆕 " : "") + "<b>" + escape(fullName(user)) + "</b>");
        who.add(user.isCarrier() ? "превозвач" : "автокъща");
        String company = joinNonBlank(", ",
                user.isCarrier() ? user.getCompanyName() : user.getDealershipName(),
                user.isCarrier() ? user.getCompanyCity() : user.getDealershipCity());
        if (!company.isEmpty()) {
            who.add(escape(company));
        }

        String contact = "📞 " + (isBlank(user.getPhone()) ? "без телефон" : escape(user.getPhone().strip()))
                + " · " + escape(user.getEmail().value());

        List<String> state = new ArrayList<>();
        LocalDate registeredOn = LocalDate.ofInstant(user.getCreatedAt(), SOFIA);
        long daysAgo = ChronoUnit.DAYS.between(registeredOn, today);
        state.add(daysAgo == 1
                ? "регистриран вчера"
                : "регистриран на " + DAY_MONTH.format(registeredOn) + " (преди " + daysAgo + " дни)");
        if (!user.isEmailVerified()) {
            state.add("имейлът не е потвърден");
        }
        if (!user.isCarrier()) {
            if (!isBlank(user.getStorefrontUrl())) {
                state.add("магазин " + escape(host(user.getStorefrontUrl())) + " е свързан");
            } else if (!isBlank(user.getPendingStorefrontUrl())) {
                state.add("магазин " + escape(host(user.getPendingStorefrontUrl())) + ", още не е свързан");
            }
        }
        if (crm != null) {
            state.add("има бележки в CRM, но без контакт");
        }
        return String.join(" · ", who) + "\n" + contact + "\n" + String.join(" · ", state);
    }

    static String fullName(User user) {
        String name = joinNonBlank(" ", user.getFirstName(), user.getLastName());
        return name.isEmpty() ? user.getEmail().value() : name;
    }

    /** "https://www.superauto.mobile.bg/" → "superauto.mobile.bg". */
    private static String host(String url) {
        return url.strip().replaceFirst("^https?://", "").replaceFirst("^www\\.", "").replaceFirst("/+$", "");
    }

    private static String joinNonBlank(String separator, String... values) {
        List<String> present = new ArrayList<>();
        for (String value : values) {
            if (!isBlank(value)) {
                present.add(value.strip());
            }
        }
        return String.join(separator, present);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * Telegram's HTML mode needs only these three escaped; everything a user typed goes through here. Line
     * breaks become spaces, so a typed value can neither break the layout nor put a split inside a tag.
     */
    static String escape(String value) {
        return value.replaceAll("[\\r\\n]+", " ")
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
