package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationCommandPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CarGenerationImageServiceTest {

    private static final String IMAGE_URL = "https://cdn.autolensio.com/cars/rav4-xa50.jpg";

    @Mock private CarGenerationCommandPort commandPort;

    @InjectMocks private CarGenerationImageService service;

    @Test
    void returnsUpdatedGenerationWhenFound() {
        when(commandPort.setImageUrl("Toyota", "RAV4", "XA50", IMAGE_URL))
                .thenReturn(Optional.of(new CarGeneration("Toyota", "RAV4", "XA50", 2019, null, true, IMAGE_URL)));

        CarGeneration result = service.setImageUrl("Toyota", "RAV4", "XA50", IMAGE_URL);

        assertEquals(IMAGE_URL, result.imageUrl());
        assertEquals("XA50", result.generationName());
    }

    @Test
    void blankUrlClearsTheImage() {
        when(commandPort.setImageUrl("Toyota", "RAV4", "XA50", null))
                .thenReturn(Optional.of(new CarGeneration("Toyota", "RAV4", "XA50", 2019, null, true, null)));

        CarGeneration result = service.setImageUrl("Toyota", "RAV4", "XA50", "  ");

        assertNull(result.imageUrl());
    }

    @Test
    void throwsNotFoundWhenGenerationMissing() {
        when(commandPort.setImageUrl("Toyota", "RAV4", "NOPE", null)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> service.setImageUrl("Toyota", "RAV4", "NOPE", null));
    }
}
