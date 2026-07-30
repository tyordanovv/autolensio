package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.user;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserUsageLimitEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserUsageLimitRepository;
import com.autolendio.autolendio_analytics.domain.model.analytics.UserUsageLimit;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.UserUsageLimitCommandPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.YearMonth;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserUsageLimitCommandAdapter implements UserUsageLimitCommandPort {

    private final UserUsageLimitRepository repository;

    @Override
    public UserUsageLimit save(UserUsageLimit limit) {
        log.debug("Saving usage limit for user: {} and month: {}",
                limit.getUserId(), limit.getUsageMonth());
        UserUsageLimitEntity entity = toEntity(limit);
        UserUsageLimitEntity saved = repository.save(entity);
        return toDomain(saved);
    }

    private UserUsageLimitEntity toEntity(UserUsageLimit domain) {
        return UserUsageLimitEntity.builder()
                .id(domain.getId())
                .userId(domain.getUserId())
                .usageMonth(domain.getUsageMonth().toString())
                .uniqueModelsQueried(domain.getUniqueModelsQueried())
                .totalQueries(domain.getTotalQueries())
                .lastUpdated(domain.getLastUpdated())
                .build();
    }

    private UserUsageLimit toDomain(UserUsageLimitEntity entity) {
        return UserUsageLimit.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .usageMonth(YearMonth.parse(entity.getUsageMonth()))
                .uniqueModelsQueried(entity.getUniqueModelsQueried())
                .totalQueries(entity.getTotalQueries())
                .lastUpdated(entity.getLastUpdated())
                .build();
    }
}