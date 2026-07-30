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
class CarGenerationStatusServiceTest {

    @Mock private CarGenerationCommandPort commandPort;

    @InjectMocks private CarGenerationStatusService service;

    @Test
    void returnsUpdatedGenerationWhenFound() {
        when(commandPort.setActive("Toyota", "RAV4", "XA50", false))
                .thenReturn(Optional.of(new CarGeneration("Toyota", "RAV4", "XA50", 2019, null, false, null)));

        CarGeneration result = service.setActive("Toyota", "RAV4", "XA50", false);

        assertFalse(result.active());
        assertEquals("XA50", result.generationName());
    }

    @Test
    void throwsNotFoundWhenGenerationMissing() {
        when(commandPort.setActive("Toyota", "RAV4", "NOPE", false)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> service.setActive("Toyota", "RAV4", "NOPE", false));
    }
}
