package com.autolendio.autolendio_analytics.application.dto.carmodel;

import com.autolendio.autolendio_analytics.application.dto.scrapeendpoint.ScrapeEndpointView;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import lombok.Builder;

import java.util.List;

/**
 * Result of onboarding a model: the scrape endpoint the scraper will poll plus every
 * generation created for that make/model, all sharing the same canonical make/model casing.
 */
@Builder
public record CarModelView(
        ScrapeEndpointView endpoint,
        List<CarGeneration> generations
) {}
