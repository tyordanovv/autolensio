package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.application.dto.profile.EmailPreferencesView;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.auth.ManageEmailPreferencesUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailPreferencesService implements ManageEmailPreferencesUseCase {

    private final UserQueryPort userQueryPort;

    @Override
    public EmailPreferencesView getByUserId(String userId) {
        return toView(loadById(userId));
    }

    @Override
    public EmailPreferencesView updateByUserId(String userId, Boolean marketingConsent, Boolean serviceNotifications) {
        return toView(userQueryPort.save(apply(loadById(userId), marketingConsent, serviceNotifications)));
    }

    @Override
    public EmailPreferencesView getByToken(String unsubscribeToken) {
        return toView(loadByToken(unsubscribeToken));
    }

    @Override
    public EmailPreferencesView updateByToken(String unsubscribeToken, Boolean marketingConsent, Boolean serviceNotifications) {
        User user = loadByToken(unsubscribeToken);
        log.info("Email preferences updated via public link: userId={}, marketingConsent={}, serviceNotifications={}",
                user.getId().value(), marketingConsent, serviceNotifications);
        return toView(userQueryPort.save(apply(user, marketingConsent, serviceNotifications)));
    }

    @Override
    public EmailPreferencesView unsubscribe(String unsubscribeToken, String list) {
        return switch (list == null ? "" : list) {
            case "marketing" -> updateByToken(unsubscribeToken, false, null);
            case "service" -> updateByToken(unsubscribeToken, null, false);
            default -> throw new IllegalArgumentException("Unknown email list: " + list);
        };
    }

    private static User apply(User user, Boolean marketingConsent, Boolean serviceNotifications) {
        User updated = user;
        // Only stamp a change when the value actually changes, so the *UpdatedAt fields keep
        // meaning "when the user decided this" rather than "when a form was last saved".
        if (marketingConsent != null && marketingConsent != user.isMarketingConsent()) {
            updated = updated.withMarketingConsent(marketingConsent);
        }
        if (serviceNotifications != null && serviceNotifications != user.isServiceNotifications()) {
            updated = updated.withServiceNotifications(serviceNotifications);
        }
        return updated;
    }

    private User loadById(String userId) {
        return userQueryPort.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId));
    }

    private User loadByToken(String unsubscribeToken) {
        return userQueryPort.findByUnsubscribeToken(unsubscribeToken)
                .orElseThrow(() -> new NotFoundException("Invalid or expired unsubscribe link"));
    }

    private EmailPreferencesView toView(User user) {
        return new EmailPreferencesView(
                user.getEmail().value(),
                user.isMarketingConsent(),
                user.getMarketingConsentUpdatedAt(),
                user.isServiceNotifications(),
                user.getServiceNotificationsUpdatedAt());
    }
}
