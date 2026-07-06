package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.domain.port.in.StandardizeCarDataUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DataStandardizationJobTest {

    @Mock
    private StandardizeCarDataUseCase standardizeCarDataUseCase;

    @InjectMocks
    private DataStandardizationJob job;

    @Test
    void shouldTriggerAllWheelDriveStandardizationOnRun() {
        job.run();

        verify(standardizeCarDataUseCase).standardizeAllWheelDrive();
    }

    @Test
    void shouldTriggerMakeCasingStandardizationOnRun() {
        job.run();

        verify(standardizeCarDataUseCase).standardizeMakeCasing();
    }

    @Test
    void shouldTriggerModelCasingStandardizationOnRun() {
        job.run();

        verify(standardizeCarDataUseCase).standardizeModelCasing();
    }
}
