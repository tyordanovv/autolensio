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
        return toView(userQueryPort.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId)));
    }

    @Override
    public EmailPreferencesView updateByUserId(String userId, boolean marketingConsent) {
        User user = userQueryPort.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId));
        return toView(userQueryPort.save(user.withMarketingConsent(marketingConsent)));
    }

    @Override
    public EmailPreferencesView getByToken(String unsubscribeToken) {
        return toView(userQueryPort.findByUnsubscribeToken(unsubscribeToken)
                .orElseThrow(() -> new NotFoundException("Invalid or expired unsubscribe link")));
    }

    @Override
    public EmailPreferencesView updateByToken(String unsubscribeToken, boolean marketingConsent) {
        User user = userQueryPort.findByUnsubscribeToken(unsubscribeToken)
                .orElseThrow(() -> new NotFoundException("Invalid or expired unsubscribe link"));
        log.info("Email preferences updated via public link: userId={}, marketingConsent={}",
                user.getId().value(), marketingConsent);
        return toView(userQueryPort.save(user.withMarketingConsent(marketingConsent)));
    }

    private EmailPreferencesView toView(User user) {
        return new EmailPreferencesView(
                user.getEmail().value(),
                user.isMarketingConsent(),
                user.getMarketingConsentUpdatedAt());
    }
}
