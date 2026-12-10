package com.autolendio.autolendio_analytics.infrastructure.cache;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager() {
        // V2 regions: renamed with the data-correctness refactor so no pre-refactor
        // entry (old window/guard semantics, hashCode()-based keys) survives deployment
        return new ConcurrentMapCacheManager("soldRawOffersV2", "activeRawOffersV2");
    }
}
