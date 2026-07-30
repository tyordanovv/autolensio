package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.domain.port.in.car.StandardizeCarDataUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DataStandardizationJobTest {

    @Mock
    private StandardizeCarDataUseCase standardizeCarDataUseCase;

    @Mock
    private CacheManager cacheManager;

    @Mock
    private Cache soldCache;

    @Mock
    private Cache activeCache;

    @InjectMocks
    private DataStandardizationJob job;

    @Test
    void shouldTriggerAllWheelDriveStandardizationOnRun() {
        job.run();

        verify(standardizeCarDataUseCase).standardizeAllWheelDrive();
    }

    @Test
    void shouldTriggerMakeCasingStandardizationOnRun() {
        job.run();

        verify(standardizeCarDataUseCase).standardizeMakeCasing();
    }

    @Test
    void shouldTriggerModelCasingStandardizationOnRun() {
        job.run();

        verify(standardizeCarDataUseCase).standardizeModelCasing();
    }

    @Test
    void shouldClearRawOfferCachesSoFreshDataReachesAnalytics() {
        when(cacheManager.getCache("soldRawOffersV2")).thenReturn(soldCache);
        when(cacheManager.getCache("activeRawOffersV2")).thenReturn(activeCache);

        job.run();

        verify(soldCache).clear();
        verify(activeCache).clear();
    }

    @Test
    void toleratesMissingCacheRegions() {
        when(cacheManager.getCache(anyString())).thenReturn(null);

        job.run();

        verify(standardizeCarDataUseCase).standardizeModelCasing();
    }
}
