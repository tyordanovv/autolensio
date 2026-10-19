package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.adminemail.AdminEmailHistoryView;
import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailCommand;
import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailResult;
import com.autolendio.autolendio_analytics.application.email.EmailBrand;
import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmail;
import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmailRecipient;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.admin.AdminEmailUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.admin.TrackEmailOpenUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.admin.AdminEmailCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.AdminEmailQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;
import com.autolendio.autolendio_analytics.domain.port.out.system.EmailNotificationPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.LifecycleEmailLogPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminEmailService implements AdminEmailUseCase, TrackEmailOpenUseCase {

    private final UserQueryPort userQueryPort;
    private final AdminEmailCommandPort commandPort;
    private final AdminEmailQueryPort queryPort;
    private final AdminEmailDispatcher dispatcher;
    private final EmailNotificationPort emailNotificationPort;
    private final LifecycleEmailLogPort lifecycleEmailLogPort;

    @Override
    public SendAdminEmailResult send(SendAdminEmailCommand command) {
        List<User> recipients = resolveRecipients(command);

        AdminEmail email = AdminEmail.create(
                command.subject(), command.htmlBody(), command.sentByUserId());
        List<AdminEmailRecipient> recipientRows = recipients.stream()
                .map(user -> AdminEmailRecipient.create(
                        email.getId(), user.getId().value(), user.getEmail().value()))
                .toList();

        commandPort.saveEmailWithRecipients(email, recipientRows);
        log.info("Admin {} queued email '{}' to {} recipients",
                command.sentByUserId(), command.subject(), recipientRows.size());

        dispatcher.dispatch(email.getId(), command.subject(), command.htmlBody());

        return new SendAdminEmailResult(email.getId(), recipientRows.size());
    }

    @Override
    public String sendTest(String subject, String htmlBody, String adminUserId) {
        User admin = userQueryPort.findById(adminUserId)
                .orElseThrow(() -> new NotFoundException("User not found: " + adminUserId));
        String to = admin.getEmail().value();
        emailNotificationPort.sendSync(new EmailMessage(
                to,
                "[TEST] " + EmailPersonalization.text(subject, admin),
                // Real token, so the preferences links in a test copy work instead of 404ing.
                EmailPersonalization.html(htmlBody, admin)
                        .replace(EmailBrand.UNSUBSCRIBE_TOKEN, admin.getUnsubscribeToken())));
        log.info("Admin {} sent a test copy of '{}' to themselves", adminUserId, subject);
        return to;
    }

    private List<User> resolveRecipients(SendAdminEmailCommand command) {
        boolean hasExplicitIds = command.recipientUserIds() != null && !command.recipientUserIds().isEmpty();
        if (hasExplicitIds == command.sendToAllActive()) {
            throw new IllegalArgumentException(
                    "Provide either recipientUserIds or sendToAllActive, not both or neither");
        }

        List<User> candidates;
        if (command.sendToAllActive()) {
            candidates = userQueryPort.findAll().stream()
                    .filter(User::isActive)
                    // Dealer-only campaigns (market news) mean nothing to a transport company.
                    .filter(user -> !command.dealersOnly() || !user.isCarrier())
                    .toList();
        } else {
            Set<String> requestedIds = new HashSet<>(command.recipientUserIds());
            List<User> users = userQueryPort.findAll().stream()
                    .filter(user -> requestedIds.contains(user.getId().value()))
                    .toList();

            Set<String> foundIds = users.stream()
                    .map(user -> user.getId().value())
                    .collect(Collectors.toSet());
            Set<String> unknown = new HashSet<>(requestedIds);
            unknown.removeAll(foundIds);
            if (!unknown.isEmpty()) {
                throw new IllegalArgumentException("Unknown user ids: " + String.join(", ", unknown));
            }
            candidates = users;
        }

        // This is the only bulk-email tool in the app, so every send — broadcast or targeted —
        // counts as a campaign/update and skips dealers who opted out of marketing consent.
        List<User> consented = candidates.stream().filter(User::isMarketingConsent).toList();
        if (consented.isEmpty()) {
            throw new IllegalArgumentException("No recipients with marketing consent to send to");
        }
        return consented;
    }

    @Override
    public List<AdminEmailHistoryView> getHistory() {
        List<AdminEmail> emails = queryPort.findAllOrderByCreatedAtDesc();
        if (emails.isEmpty()) {
            return List.of();
        }

        Map<String, List<AdminEmailRecipient>> recipientsByEmailId = queryPort
                .findRecipientsByEmailIds(emails.stream().map(AdminEmail::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(AdminEmailRecipient::getAdminEmailId));

        Map<String, String> emailByUserId = userQueryPort.findAll().stream()
                .collect(Collectors.toMap(
                        user -> user.getId().value(),
                        user -> user.getEmail().value(),
                        (first, second) -> first));

        return emails.stream()
                .map(email -> toHistoryView(email, recipientsByEmailId, emailByUserId))
                .toList();
    }

    private AdminEmailHistoryView toHistoryView(
            AdminEmail email,
            Map<String, List<AdminEmailRecipient>> recipientsByEmailId,
            Map<String, String> emailByUserId
    ) {
        List<AdminEmailHistoryView.RecipientView> recipientViews = recipientsByEmailId
                .getOrDefault(email.getId(), List.of())
                .stream()
                .map(recipient -> AdminEmailHistoryView.RecipientView.builder()
                        .userId(recipient.getUserId())
                        .email(recipient.getRecipientEmail())
                        .status(recipient.getStatus())
                        .errorMessage(recipient.getErrorMessage())
                        .sentAt(recipient.getSentAt())
                        .openedAt(recipient.getOpenedAt())
                        .build())
                .toList();

        return AdminEmailHistoryView.builder()
                .id(email.getId())
                .subject(email.getSubject())
                .bodyHtml(email.getBodyHtml())
                .sentByUserId(email.getSentByUserId())
                .senderEmail(emailByUserId.get(email.getSentByUserId()))
                .createdAt(email.getCreatedAt())
                .recipients(recipientViews)
                .build();
    }

    @Override
    public void trackOpen(String trackingToken) {
        // Silently ignores unknown tokens — never reveal token validity to anonymous callers.
        Instant now = Instant.now();
        if (!lifecycleEmailLogPort.markOpened(trackingToken, now)) {
            commandPort.markOpenedIfFirst(trackingToken, now);
        }
    }

    @Override
    public void trackClick(String trackingToken) {
        Instant now = Instant.now();
        if (!lifecycleEmailLogPort.markClicked(trackingToken, now)) {
            commandPort.markClickedIfFirst(trackingToken, now);
        }
    }
}
