package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car;

import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;

public record CarGenerationResponse(
        String make,
        String model,
        String generation,
        Integer startYear,
        Integer endYear,
        boolean active,
        String imageUrl
) {
    public static CarGenerationResponse from(CarGeneration g) {
        return new CarGenerationResponse(
                g.make(),
                g.model(),
                g.generationName(),
                g.startYear(),
                g.endYear(),
                g.active(),
                g.imageUrl()
        );
    }
}
