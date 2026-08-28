package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.carmodel.AddCarGenerationsCommand;
import com.autolendio.autolendio_analytics.application.dto.carmodel.OnboardCarModelCommand;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.DuplicateNameException;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AddCarGenerationsServiceTest {

    @Mock private CarGenerationCommandPort generationCommandPort;
    @Mock private CarGenerationQueryPort generationQueryPort;

    @InjectMocks private AddCarGenerationsService service;

    private AddCarGenerationsCommand command(String make, String model) {
        return AddCarGenerationsCommand.builder()
                .make(make)
                .model(model)
                .generations(List.of(
                        OnboardCarModelCommand.GenerationSpec.builder()
                                .generationName("XA60").startYear(2025).endYear(null).build()))
                .build();
    }

    @Test
    void addsGenerationUsingExistingCasing() {
        when(generationQueryPort.findAllGenerations()).thenReturn(List.of(
                new CarGeneration("Toyota", "RAV4", "XA50", 2019, 2024, true, null)));
        when(generationCommandPort.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));

        service.addGenerations(command("toyota", "rav4"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CarGeneration>> captor = ArgumentCaptor.forClass(List.class);
        verify(generationCommandPort).saveAll(captor.capture());
        assertEquals("Toyota", captor.getValue().get(0).make());
        assertEquals("RAV4", captor.getValue().get(0).model());
        assertEquals("XA60", captor.getValue().get(0).generationName());
    }

    @Test
    void rejectsUnknownMake() {
        when(generationQueryPort.findAllGenerations()).thenReturn(List.of());

        assertThrows(NotFoundException.class, () -> service.addGenerations(command("Tesla", "Model 3")));
    }

    @Test
    void rejectsUnknownModelForKnownMake() {
        when(generationQueryPort.findAllGenerations()).thenReturn(List.of(
                new CarGeneration("Toyota", "RAV4", "XA50", 2019, null, true, null)));

        assertThrows(NotFoundException.class, () -> service.addGenerations(command("Toyota", "Corolla")));
    }

    @Test
    void rejectsEmptyGenerations() {
        AddCarGenerationsCommand cmd = AddCarGenerationsCommand.builder()
                .make("Toyota").model("RAV4").generations(List.of()).build();

        assertThrows(IllegalArgumentException.class, () -> service.addGenerations(cmd));
    }

    @Test
    void translatesUniqueViolationToDuplicateName() {
        when(generationQueryPort.findAllGenerations()).thenReturn(List.of(
                new CarGeneration("Toyota", "RAV4", "XA50", 2019, null, true, null)));
        when(generationCommandPort.saveAll(anyList()))
                .thenThrow(new DataIntegrityViolationException("dup"));

        assertThrows(DuplicateNameException.class, () -> service.addGenerations(command("Toyota", "RAV4")));
    }
}
