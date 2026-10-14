package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.user;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserUsageLimitEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserUsageLimitRepository;
import com.autolendio.autolendio_analytics.domain.model.analytics.UserUsageLimit;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.UserUsageLimitQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserUsageLimitQueryAdapter implements UserUsageLimitQueryPort {

    private final UserUsageLimitRepository repository;

    @Override
    public Optional<UserUsageLimit> findByUserIdAndMonth(String userId, YearMonth month) {
        log.debug("Finding usage limit for user: {} and month: {}", userId, month);
        String monthStr = month.toString();
        return repository.findByUserIdAndUsageMonth(userId, monthStr)
                .map(this::toDomain);
    }

    @Override
    public List<UserUsageLimit> findAllByMonth(YearMonth month) {
        return repository.findAllByUsageMonth(month.toString()).stream()
                .map(this::toDomain)
                .toList();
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