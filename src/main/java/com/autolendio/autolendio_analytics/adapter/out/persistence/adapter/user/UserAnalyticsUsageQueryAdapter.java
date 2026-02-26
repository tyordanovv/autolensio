package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.user;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserAnalyticsUsageEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserAnalyticsUsageRepository;
import com.autolendio.autolendio_analytics.domain.model.UserAnalyticsUsage;
import com.autolendio.autolendio_analytics.domain.port.out.UserAnalyticsUsageQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserAnalyticsUsageQueryAdapter implements UserAnalyticsUsageQueryPort {

    private final UserAnalyticsUsageRepository repository;

    @Override
    public List<UserAnalyticsUsage> findByUserIdAndMonth(String userId, YearMonth month) {
        String monthStr = month.toString();
        return repository.findByUserIdAndUsageMonthOrderByQueriedAtDesc(userId, monthStr)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Set<String> findUniqueModelsQueriedByUserInMonth(String userId, YearMonth month) {
        return repository.findUniqueModelKeysByUserIdAndMonth(userId, month.toString());
    }

    @Override
    public int countQueriesByUserInMonth(String userId, YearMonth month) {
        return repository.countByUserIdAndMonth(userId, month.toString());
    }

    @Override
    public boolean hasUserQueriedModelInMonth(String userId, String modelKey, YearMonth month) {
        String[] parts = modelKey.split(":");
        if (parts.length != 3) return false;

        return repository.existsByUserIdAndModelAndMonth(
                userId, parts[0], parts[1], parts[2], month.toString());
    }

    private UserAnalyticsUsage toDomain(UserAnalyticsUsageEntity entity) {
        return UserAnalyticsUsage.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .make(entity.getMake())
                .model(entity.getModel())
                .generation(entity.getGeneration())
                .usageMonth(YearMonth.parse(entity.getUsageMonth()))
                .queriedAt(entity.getQueriedAt())
                .queryFingerprint(entity.getQueryFingerprint())
                .build();
    }
}