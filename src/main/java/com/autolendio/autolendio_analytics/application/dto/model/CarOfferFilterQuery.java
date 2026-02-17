package com.autolendio.autolendio_analytics.application.dto.model;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class CarOfferFilterQuery {
    String make;
    String model;
    String generation;
    Integer minPs;
    Integer maxPs;
    Integer minYear;
    Integer maxYear;
    Integer minKm;
    Integer maxKm;
    String engine;
}