package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationCommandPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.DuplicateNameException;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CarGenerationDetailsServiceTest {

    @Mock private CarGenerationCommandPort commandPort;

    @InjectMocks private CarGenerationDetailsService service;

    @Test
    void keepsCurrentNameWhenNewNameOmitted() {
        when(commandPort.updateDetails("Toyota", "RAV4", "XA50", "XA50", 2018, 2023))
                .thenReturn(Optional.of(new CarGeneration("Toyota", "RAV4", "XA50", 2018, 2023, true, null)));

        CarGeneration result = service.edit("Toyota", "RAV4", "XA50", null, 2018, 2023);

        assertEquals("XA50", result.generationName());
        assertEquals(2018, result.startYear());
        assertEquals(2023, result.endYear());
    }

    @Test
    void renamesToTrimmedNewName() {
        when(commandPort.updateDetails("Toyota", "RAV4", "XA50", "XA50 Facelift", 2019, null))
                .thenReturn(Optional.of(new CarGeneration("Toyota", "RAV4", "XA50 Facelift", 2019, null, true, null)));

        CarGeneration result = service.edit("Toyota", "RAV4", "XA50", "  XA50 Facelift  ", 2019, null);

        assertEquals("XA50 Facelift", result.generationName());
        verify(commandPort).updateDetails("Toyota", "RAV4", "XA50", "XA50 Facelift", 2019, null);
    }

    @Test
    void rejectsEndYearBeforeStartYear() {
        assertThrows(IllegalArgumentException.class,
                () -> service.edit("Toyota", "RAV4", "XA50", null, 2020, 2015));
    }

    @Test
    void throwsNotFoundWhenGenerationMissing() {
        when(commandPort.updateDetails("Toyota", "RAV4", "NOPE", "NOPE", 2020, null))
                .thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> service.edit("Toyota", "RAV4", "NOPE", null, 2020, null));
    }

    @Test
    void translatesUniqueViolationToDuplicateName() {
        when(commandPort.updateDetails("Toyota", "RAV4", "XA50", "XA40", 2019, null))
                .thenThrow(new DataIntegrityViolationException("dup"));

        assertThrows(DuplicateNameException.class,
                () -> service.edit("Toyota", "RAV4", "XA50", "XA40", 2019, null));
    }
}
