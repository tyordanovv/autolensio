package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.domain.port.in.auth.AuthSessionUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Deletes expired refresh tokens every night. An expired token is refused whatever its row says,
 * so the rows only cost space: one per sign-in and one per daily refresh of every session.
 */
@Component
@RequiredArgsConstructor
public class AuthSessionCleanupJob {

    private final AuthSessionUseCase authSessions;

    @Scheduled(cron = "0 40 4 * * *", zone = "Europe/Sofia")
    public void purgeExpiredRefreshTokens() {
        authSessions.purgeExpired();
    }
}
