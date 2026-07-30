package com.autolendio.autolendio_analytics.domain.model.admin;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;

@Value
@Builder(toBuilder = true)
public class ScrapeEndpoint {

    Long id;
    String url;
    String make;
    String model;
    boolean active;
    Instant createdAt;

    public static ScrapeEndpoint create(String url, String make, String model) {
        validate(url, make, model);

        return ScrapeEndpoint.builder()
                .url(url.trim())
                .make(make.trim())
                .model(model.trim())
                .active(true)
                .createdAt(Instant.now())
                .build();
    }

    public ScrapeEndpoint update(String url, String make, String model, boolean active) {
        validate(url, make, model);

        return this.toBuilder()
                .url(url.trim())
                .make(make.trim())
                .model(model.trim())
                .active(active)
                .build();
    }

    private static void validate(String url, String make, String model) {
        if (url == null || !url.startsWith("http")) {
            throw new IllegalArgumentException("URL must be an absolute http(s) URL");
        }
        if (make == null || make.isBlank()) {
            throw new IllegalArgumentException("Make cannot be blank");
        }
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("Model cannot be blank");
        }
    }
}
