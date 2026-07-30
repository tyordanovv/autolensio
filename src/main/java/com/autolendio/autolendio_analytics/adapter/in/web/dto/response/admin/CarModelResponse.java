package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin;

import com.autolendio.autolendio_analytics.application.dto.carmodel.CarModelView;
import lombok.Builder;

import java.util.List;

@Builder
public record CarModelResponse(
        ScrapeEndpointResponse endpoint,
        List<GenerationResponse> generations
) {
    @Builder
    public record GenerationResponse(
            String make,
            String model,
            String generationName,
            Integer startYear,
            Integer endYear,
            String imageUrl
    ) {}

    public static CarModelResponse from(CarModelView view) {
        return CarModelResponse.builder()
                .endpoint(ScrapeEndpointResponse.from(view.endpoint()))
                .generations(view.generations().stream()
                        .map(g -> GenerationResponse.builder()
                                .make(g.make())
                                .model(g.model())
                                .generationName(g.generationName())
                                .startYear(g.startYear())
                                .endYear(g.endYear())
                                .imageUrl(g.imageUrl())
                                .build())
                        .toList())
                .build();
    }
}
