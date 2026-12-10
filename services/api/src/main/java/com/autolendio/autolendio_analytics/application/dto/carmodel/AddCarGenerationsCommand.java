package com.autolendio.autolendio_analytics.application.dto.carmodel;

import lombok.Builder;

import java.util.List;

@Builder
public record AddCarGenerationsCommand(
        String make,
        String model,
        List<OnboardCarModelCommand.GenerationSpec> generations
) {}
