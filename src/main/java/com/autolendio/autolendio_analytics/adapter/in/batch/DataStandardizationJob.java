package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.domain.port.in.StandardizeCarDataUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataStandardizationJob {

    private final StandardizeCarDataUseCase standardizeCarDataUseCase;

    @Scheduled(cron = "0 0 3 * * *")
    public void run() {
        log.info("DataStandardizationJob triggered");
        standardizeCarDataUseCase.standardizeAllWheelDrive();
        standardizeCarDataUseCase.standardizeMakeCasing();
        standardizeCarDataUseCase.standardizeModelCasing();
    }
}
