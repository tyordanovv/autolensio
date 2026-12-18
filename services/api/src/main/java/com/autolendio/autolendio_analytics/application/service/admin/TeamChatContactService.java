package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.domain.model.admin.CrmNote;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatButton;
import com.autolendio.autolendio_analytics.domain.port.out.admin.CrmNoteCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.CrmNoteQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.security.SecurityProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

import static com.autolendio.autolendio_analytics.application.service.admin.TeamDigestService.SOFIA;

/**
 * The morning digest's "✅ Потърсен" buttons: a press writes a CRM note with today's contact date, which is what
 * takes the account off tomorrow's "to contact" list ({@code crm.md}), and the button turns into a record of who
 * pressed it.
 *
 * <p>The note's author must be an account ({@code user_crm_notes.author_user_id} references {@code users}), and a
 * Telegram user is not one, so the note is written in the name of the first admin email that has an account and
 * says in its text who pressed the button.
 */
@Service
@Slf4j
public class TeamChatContactService {

    static final String CONTACTED = "contacted:";
    static final String DONE = "done:";
    private static final int MAX_LABEL = 60;
    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("dd.MM");

    private final UserQueryPort userQueryPort;
    private final CrmNoteQueryPort crmNoteQueryPort;
    private final CrmNoteCommandPort crmNoteCommandPort;
    private final SecurityProperties securityProperties;
    private final Clock clock;

    /** What the presser is told, and what the button becomes (null: leave it as it is). */
    record Outcome(String notice, TeamChatButton replacement) {
    }

    @Autowired
    public TeamChatContactService(UserQueryPort userQueryPort, CrmNoteQueryPort crmNoteQueryPort,
                                  CrmNoteCommandPort crmNoteCommandPort, SecurityProperties securityProperties) {
        this(userQueryPort, crmNoteQueryPort, crmNoteCommandPort, securityProperties, Clock.systemUTC());
    }

    TeamChatContactService(UserQueryPort userQueryPort, CrmNoteQueryPort crmNoteQueryPort,
                           CrmNoteCommandPort crmNoteCommandPort, SecurityProperties securityProperties, Clock clock) {
        this.userQueryPort = userQueryPort;
        this.crmNoteQueryPort = crmNoteQueryPort;
        this.crmNoteCommandPort = crmNoteCommandPort;
        this.securityProperties = securityProperties;
        this.clock = clock;
    }

    /** The button under the digest for one account, or empty when its id would not fit in a button. */
    static Optional<TeamChatButton> button(User user) {
        String data = CONTACTED + user.getId().value();
        if (data.getBytes(StandardCharsets.UTF_8).length > TeamChatButton.MAX_DATA_BYTES) {
            return Optional.empty();
        }
        return Optional.of(new TeamChatButton(label("✅ Потърсен · " + TeamDigestService.fullName(user)), data));
    }

    Outcome press(String data, String pressedBy) {
        if (data.startsWith(DONE)) {
            return new Outcome("Вече е отбелязан.", null);
        }
        if (!data.startsWith(CONTACTED)) {
            return new Outcome("Този бутон вече не работи.", null);
        }
        String userId = data.substring(CONTACTED.length());
        Optional<User> user = userQueryPort.findById(userId);
        if (user.isEmpty()) {
            return new Outcome("Профилът вече не съществува.", new TeamChatButton("✖ Изтрит профил", DONE + userId));
        }
        String name = TeamDigestService.fullName(user.get());

        Optional<LocalDate> contacted = crmNoteQueryPort.findByUserId(userId).stream()
                .map(CrmNote::getContactedOn)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder());
        if (contacted.isPresent()) {
            return new Outcome(name + " вече е потърсен на " + DAY_MONTH.format(contacted.get()) + ".",
                    new TeamChatButton(label("✔ " + name + " · потърсен " + DAY_MONTH.format(contacted.get())),
                            DONE + userId));
        }

        Optional<String> author = author();
        if (author.isEmpty()) {
            return new Outcome("Няма админ профил, на чието име да се запише. Отбележете го в админ панела.", null);
        }
        // CrmNote refuses a date after the server's today; in the hours when Sofia is already a day ahead of the
        // server's zone, today in Sofia would be refused.
        LocalDate sofiaToday = LocalDate.now(clock.withZone(SOFIA));
        LocalDate serverToday = LocalDate.now(clock.withZone(ZoneId.systemDefault()));
        LocalDate day = sofiaToday.isAfter(serverToday) ? serverToday : sofiaToday;
        crmNoteCommandPort.save(CrmNote.create(userId, author.get(),
                "Потърсен. Отбелязано в Telegram от " + pressedBy + (pressedBy.endsWith(".") ? "" : "."), day));
        log.info("CRM contact recorded from the team chat: user={} day={}", userId, day);
        return new Outcome("✅ " + name + " е отбелязан като потърсен.",
                new TeamChatButton(label("✔ " + name + " · " + pressedBy), DONE + userId));
    }

    private Optional<String> author() {
        if (securityProperties.adminEmails() == null) {
            return Optional.empty();
        }
        return securityProperties.adminEmails().stream()
                .map(userQueryPort::findByEmailIgnoreCase)
                .flatMap(Optional::stream)
                .map(admin -> admin.getId().value())
                .findFirst();
    }

    private static String label(String text) {
        return text.length() <= MAX_LABEL ? text : text.substring(0, MAX_LABEL - 1) + "…";
    }
}
