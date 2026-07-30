package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.user;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserAnalyticsUsageEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserAnalyticsUsageRepository;
import com.autolendio.autolendio_analytics.domain.model.analytics.UserAnalyticsUsage;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.UserAnalyticsUsageCommandPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.YearMonth;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserAnalyticsUsageCommandAdapter implements UserAnalyticsUsageCommandPort {

    private final UserAnalyticsUsageRepository repository;

    @Override
    public UserAnalyticsUsage save(UserAnalyticsUsage usage) {
        UserAnalyticsUsageEntity entity = toEntity(usage);
        UserAnalyticsUsageEntity saved = repository.save(entity);
        return toDomain(saved);
    }

    private UserAnalyticsUsageEntity toEntity(UserAnalyticsUsage domain) {
        return UserAnalyticsUsageEntity.builder()
                .id(domain.getId())
                .userId(domain.getUserId())
                .make(domain.getMake())
                .model(domain.getModel())
                .generation(domain.getGeneration())
                .usageMonth(domain.getUsageMonth().toString())
                .queriedAt(domain.getQueriedAt())
                .queryFingerprint(domain.getQueryFingerprint())
                .build();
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