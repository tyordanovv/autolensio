package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.domain.port.in.system.DataRetentionUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Deletes personal data past its retention period every night ({@code DataRetentionService}). */
@Component
@RequiredArgsConstructor
public class DataRetentionJob {

    private final DataRetentionUseCase dataRetention;

    @Scheduled(cron = "0 50 4 * * *", zone = "Europe/Sofia")
    public void purgeExpiredData() {
        dataRetention.purgeExpired();
    }
}
