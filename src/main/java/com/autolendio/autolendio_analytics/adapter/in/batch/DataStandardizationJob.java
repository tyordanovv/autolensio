package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.domain.port.in.car.StandardizeCarDataUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataStandardizationJob {

    private final StandardizeCarDataUseCase standardizeCarDataUseCase;
    private final CacheManager cacheManager;

    @Scheduled(cron = "0 0 3 * * *")
    public void run() {
        log.info("DataStandardizationJob triggered");
        standardizeCarDataUseCase.standardizeAllWheelDrive();
        standardizeCarDataUseCase.standardizeMakeCasing();
        standardizeCarDataUseCase.standardizeModelCasing();
        evictRawOfferCaches();
    }

    /**
     * The raw-offer caches have no TTL, so without this nightly clear the sliding 90-day
     * sold window (and the standardization rewrites above) would stay invisible until the
     * next redeploy.
     */
    private void evictRawOfferCaches() {
        for (String name : new String[]{"soldRawOffersV2", "activeRawOffersV2"}) {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        }
        log.info("Cleared raw offer caches");
    }
}
