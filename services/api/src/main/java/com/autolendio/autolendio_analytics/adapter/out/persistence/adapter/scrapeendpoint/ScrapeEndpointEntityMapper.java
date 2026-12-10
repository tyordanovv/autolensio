package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.scrapeendpoint;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.ScrapeEndpointEntity;
import com.autolendio.autolendio_analytics.domain.model.admin.ScrapeEndpoint;

final class ScrapeEndpointEntityMapper {

    private ScrapeEndpointEntityMapper() {}

    static ScrapeEndpoint toDomain(ScrapeEndpointEntity entity) {
        return ScrapeEndpoint.builder()
                .id(entity.getId())
                .url(entity.getUrl())
                .make(entity.getMake())
                .model(entity.getModel())
                .active(entity.isActive())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
