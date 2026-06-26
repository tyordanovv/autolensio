package com.autolendio.autolendio_analytics.infrastructure.cache;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public Executor analyticsExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    @Bean
    public CacheManager cacheManager() {
        return new ConcurrentMapCacheManager(
                "fuelGearboxStats",
                "priceVelocity",
                "mileageVelocity",
                "soldUnitsTrend"
        );
    }
}