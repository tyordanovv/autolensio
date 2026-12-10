package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.port.in.car.SetCarGenerationImageUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationCommandPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin set/clear of the display image on a single generation, identified by its natural key
 * (make, model, generationName). A null imageUrl clears the image — the frontend then simply
 * renders no picture for that generation.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CarGenerationImageService implements SetCarGenerationImageUseCase {

    private final CarGenerationCommandPort commandPort;

    @Transactional
    @Override
    public CarGeneration setImageUrl(String make, String model, String generationName, String imageUrl) {
        log.info("Setting generation {}/{}/{} imageUrl={}", make, model, generationName, imageUrl);
        return commandPort.setImageUrl(make, model, generationName, normalize(imageUrl))
                .orElseThrow(() -> new NotFoundException(
                        "Generation not found: %s %s %s".formatted(make, model, generationName)));
    }

    private String normalize(String imageUrl) {
        return (imageUrl == null || imageUrl.isBlank()) ? null : imageUrl.trim();
    }
}
