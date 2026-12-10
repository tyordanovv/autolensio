package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.carmodel.CarModelView;
import com.autolendio.autolendio_analytics.application.dto.carmodel.OnboardCarModelCommand;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.model.admin.ScrapeEndpoint;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.ScrapeEndpointCommandPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.DuplicateNameException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarModelOnboardingServiceTest {

    @Mock private ScrapeEndpointCommandPort scrapeEndpointCommandPort;
    @Mock private CarGenerationCommandPort generationCommandPort;
    @Mock private CarGenerationQueryPort generationQueryPort;

    @InjectMocks private CarModelOnboardingService service;

    private OnboardCarModelCommand command(String make, String model) {
        return OnboardCarModelCommand.builder()
                .url("https://www.mobile.bg/obiavi/toyota/rav4")
                .make(make)
                .model(model)
                .generations(List.of(
                        OnboardCarModelCommand.GenerationSpec.builder()
                                .generationName("XA50").startYear(2019).endYear(null).build()))
                .build();
    }

    private void stubSaves() {
        when(scrapeEndpointCommandPort.save(any())).thenAnswer(i -> i.getArgument(0));
        when(generationCommandPort.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void snapsMakeAndModelToExistingCarGenerationsCasing() {
        // car_generations already stores "Toyota"/"RAV4"; a lowercase request must not create
        // a second casing that would split GROUP BY make and miss the detail-page join.
        when(generationQueryPort.findAllGenerations()).thenReturn(List.of(
                new CarGeneration("Toyota", "RAV4", "XA40", 2013, 2018, true, null)));
        stubSaves();

        service.onboard(command("toyota", "rav4"));

        ArgumentCaptor<ScrapeEndpoint> endpointCaptor = ArgumentCaptor.forClass(ScrapeEndpoint.class);
        verify(scrapeEndpointCommandPort).save(endpointCaptor.capture());
        assertEquals("Toyota", endpointCaptor.getValue().getMake());
        assertEquals("RAV4", endpointCaptor.getValue().getModel());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CarGeneration>> genCaptor = ArgumentCaptor.forClass(List.class);
        verify(generationCommandPort).saveAll(genCaptor.capture());
        assertEquals("Toyota", genCaptor.getValue().get(0).make());
        assertEquals("RAV4", genCaptor.getValue().get(0).model());
    }

    @Test
    void keepsProvidedCasingForBrandNewMake() {
        // No existing generation for this make: the admin's spelling becomes canonical, so
        // initialisms like BMW/VW are preserved rather than auto-title-cased.
        when(generationQueryPort.findAllGenerations()).thenReturn(List.of());
        stubSaves();

        CarModelView view = service.onboard(command("VW", "Golf"));

        assertEquals("VW", view.endpoint().make());
        assertEquals("VW", view.generations().get(0).make());
        assertEquals("Golf", view.generations().get(0).model());
    }

    @Test
    void persistsImageUrlWhenProvided() {
        when(generationQueryPort.findAllGenerations()).thenReturn(List.of());
        stubSaves();

        OnboardCarModelCommand cmd = OnboardCarModelCommand.builder()
                .url("https://www.mobile.bg/obiavi/toyota/rav4")
                .make("Toyota")
                .model("RAV4")
                .generations(List.of(
                        OnboardCarModelCommand.GenerationSpec.builder()
                                .generationName("XA50").startYear(2019)
                                .imageUrl("https://cdn.autolensio.com/cars/rav4-xa50.jpg").build(),
                        OnboardCarModelCommand.GenerationSpec.builder()
                                .generationName("XA40").startYear(2013).endYear(2018).build()))
                .build();

        CarModelView view = service.onboard(cmd);

        assertEquals("https://cdn.autolensio.com/cars/rav4-xa50.jpg", view.generations().get(0).imageUrl());
        assertNull(view.generations().get(1).imageUrl());
    }

    @Test
    void rejectsEmptyGenerations() {
        OnboardCarModelCommand cmd = OnboardCarModelCommand.builder()
                .url("https://www.mobile.bg/x").make("Toyota").model("RAV4").generations(List.of()).build();

        assertThrows(IllegalArgumentException.class, () -> service.onboard(cmd));
        verifyNoInteractions(scrapeEndpointCommandPort, generationCommandPort);
    }

    @Test
    void translatesUniqueViolationToDuplicateName() {
        when(generationQueryPort.findAllGenerations()).thenReturn(List.of());
        when(scrapeEndpointCommandPort.save(any()))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("dup url"));

        assertThrows(DuplicateNameException.class, () -> service.onboard(command("Toyota", "RAV4")));
    }
}
