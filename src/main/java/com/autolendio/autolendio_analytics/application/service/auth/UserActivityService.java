package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.domain.port.in.auth.RecordUserActivityUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserActivityCommandPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps {@code users.last_seen_at} roughly current without a database write per request: an
 * in-memory map remembers when each user was last written, and the database is touched at most
 * once per {@link #WRITE_INTERVAL} per user per instance. Hour resolution is plenty for "who
 * still uses the app", which is all the field answers.
 */
@Service
@Slf4j
public class UserActivityService implements RecordUserActivityUseCase {

    static final Duration WRITE_INTERVAL = Duration.ofHours(1);

    private final UserActivityCommandPort activityCommandPort;
    private final Map<String, Instant> lastWriteByUser = new ConcurrentHashMap<>();

    public UserActivityService(UserActivityCommandPort activityCommandPort) {
        this.activityCommandPort = activityCommandPort;
    }

    @Override
    public void recordActivity(String userId) {
        Instant now = Instant.now();
        Instant previous = lastWriteByUser.get(userId);
        if (previous != null && previous.isAfter(now.minus(WRITE_INTERVAL))) {
            return;
        }
        lastWriteByUser.put(userId, now);
        try {
            activityCommandPort.touchLastSeen(userId, now, now.minus(WRITE_INTERVAL));
        } catch (RuntimeException e) {
            // Activity is a statistic; it must never fail the request that produced it.
            log.warn("Could not record activity for user {}: {}", userId, e.getMessage());
        }
    }
}
