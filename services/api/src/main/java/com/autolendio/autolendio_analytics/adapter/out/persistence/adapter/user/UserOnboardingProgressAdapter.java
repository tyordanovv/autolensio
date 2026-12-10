package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.user;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserOnboardingProgressEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserOnboardingProgressRepository;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserOnboardingProgressPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class UserOnboardingProgressAdapter implements UserOnboardingProgressPort {

    private final UserOnboardingProgressRepository repository;

    @Override
    public Set<String> findCompletedTourKeys(String userId) {
        return repository.findByUserId(userId).stream()
                .map(UserOnboardingProgressEntity::getTourKey)
                .collect(Collectors.toSet());
    }

    @Override
    public void markComplete(String userId, String tourKey) {
        repository.save(UserOnboardingProgressEntity.builder()
                .userId(userId)
                .tourKey(tourKey)
                .completedAt(Instant.now())
                .build());
    }
}
