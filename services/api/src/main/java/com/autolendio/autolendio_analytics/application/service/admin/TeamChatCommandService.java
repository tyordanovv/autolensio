package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.domain.model.system.DeployedVersion;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatCommand;
import com.autolendio.autolendio_analytics.domain.port.in.admin.HandleTeamChatCommandsUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.WebAppVersionPort;
import com.autolendio.autolendio_analytics.infrastructure.app.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * Answers commands in the team's Telegram chat. {@code /version} reports which commit each app is running: the API
 * from its own build-info, the dealer and carrier apps from the {@code version.json} their deploys write.
 *
 * <p>Commands sent before this process started are ignored: after a restart Telegram hands back whatever was left
 * unread, and answering a day-old {@code /version} would only confuse. An unreachable Telegram is logged once
 * when it starts failing and once when it recovers, not every five seconds.
 */
@Service
@Slf4j
public class TeamChatCommandService implements HandleTeamChatCommandsUseCase {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
            .withZone(TeamDigestService.SOFIA);
    static final String HELP = "<b>Команди</b>\n/version · кои версии на API и приложенията работят в момента";

    private final TeamChatPort teamChat;
    private final TeamChatCommandPort commands;
    private final WebAppVersionPort webAppVersions;
    private final AppProperties appProperties;
    private final String repoUrl;
    private final DeployedVersion apiVersion;
    private final Instant runningSince;
    private final Instant startedAt;
    private boolean unreachable;

    @Autowired
    public TeamChatCommandService(TeamChatPort teamChat,
                                  TeamChatCommandPort commands,
                                  WebAppVersionPort webAppVersions,
                                  AppProperties appProperties,
                                  ObjectProvider<BuildProperties> buildProperties,
                                  @Value("${app.telegram.repo-url:https://github.com/tyordanovv/autolensio}") String repoUrl) {
        this(teamChat, commands, webAppVersions, appProperties, repoUrl,
                apiVersion(buildProperties.getIfAvailable()),
                Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime()),
                Clock.systemUTC());
    }

    TeamChatCommandService(TeamChatPort teamChat,
                           TeamChatCommandPort commands,
                           WebAppVersionPort webAppVersions,
                           AppProperties appProperties,
                           String repoUrl,
                           DeployedVersion apiVersion,
                           Instant runningSince,
                           Clock clock) {
        this.teamChat = teamChat;
        this.commands = commands;
        this.webAppVersions = webAppVersions;
        this.appProperties = appProperties;
        this.repoUrl = repoUrl.replaceFirst("/+$", "");
        this.apiVersion = apiVersion;
        this.runningSince = runningSince;
        this.startedAt = clock.instant();
    }

    private static DeployedVersion apiVersion(BuildProperties build) {
        if (build == null) {
            return null;
        }
        return new DeployedVersion(build.get("commit"), build.get("commit-subject"), build.getTime());
    }

    @Override
    public void handleNewCommands() {
        if (!teamChat.isConfigured()) {
            return;
        }
        List<TeamChatCommand> received;
        try {
            received = commands.fetchNewCommands();
        } catch (RuntimeException e) {
            if (!unreachable) {
                log.warn("Team chat commands unavailable: {}", e.getMessage());
                unreachable = true;
            }
            return;
        }
        if (unreachable) {
            log.info("Team chat commands available again");
            unreachable = false;
        }
        for (TeamChatCommand command : received) {
            if (command.sentAt().isBefore(startedAt)) {
                continue;
            }
            String reply = switch (command.name()) {
                case "version" -> versionReport();
                case "start", "help" -> HELP;
                default -> null;
            };
            if (reply == null) {
                continue;
            }
            try {
                teamChat.post(reply);
                log.info("Team chat command answered: command={}", command.name());
            } catch (RuntimeException e) {
                log.warn("Team chat reply failed: command={} error={}", command.name(), e.getMessage());
            }
        }
    }

    String versionReport() {
        StringBuilder text = new StringBuilder("<b>Версии</b>\n\n")
                .append(describe("API", Optional.ofNullable(apiVersion), "няма данни за билда"))
                .append("\nРаботи от ").append(WHEN.format(runningSince))
                .append("\n\n")
                .append(describe("Дилърско приложение", webAppVersions.fetch(appProperties.frontendUrl()),
                        "няма version.json, ще се появи след следващото качване"))
                .append("\n\n")
                .append(describe("Приложение за превозвачи", webAppVersions.fetch(appProperties.carrierFrontendUrl()),
                        "няма version.json, ще се появи след следващото качване"))
                .append("\n\nБотът работи ✅");
        return text.toString();
    }

    /** "<b>API</b> · abc1234 · 16.12.2026 18:40" and the commit's subject on the next line. */
    private String describe(String app, Optional<DeployedVersion> version, String whenMissing) {
        if (version.isEmpty()) {
            return "<b>" + app + "</b> · " + whenMissing;
        }
        DeployedVersion v = version.get();
        StringBuilder line = new StringBuilder("<b>").append(app).append("</b> · ");
        if (v.isLocalBuild()) {
            line.append("локален билд");
        } else if (!v.commit().matches("[0-9a-fA-F]{7,40}")) {
            line.append(TeamDigestService.escape(v.shortCommit()));
        } else {
            line.append("<a href=\"").append(repoUrl).append("/commit/").append(v.commit()).append("\">")
                    .append(v.shortCommit()).append("</a>");
        }
        if (v.builtAt() != null) {
            line.append(" · ").append(WHEN.format(v.builtAt()));
        }
        if (!v.isLocalBuild() && v.subject() != null && !v.subject().isBlank()) {
            line.append('\n').append(TeamDigestService.escape(v.subject()));
        }
        return line.toString();
    }
}
