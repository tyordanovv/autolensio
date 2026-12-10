package com.autolendio.autolendio_analytics.application.service.car;

import com.autolendio.autolendio_analytics.domain.port.out.car.CarOfferStandardizationPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CarDataStandardizationServiceTest {

    @Mock
    private CarOfferStandardizationPort standardizationPort;

    @InjectMocks
    private CarDataStandardizationService service;

    @Test
    void shouldStopAfterFirstBatchWhenFewerRowsThanBatchSizeAreProcessed() {
        when(standardizationPort.standardizeAllWheelDrive(CarDataStandardizationService.BATCH_SIZE))
                .thenReturn(3);

        service.standardizeAllWheelDrive();

        verify(standardizationPort, times(1)).standardizeAllWheelDrive(CarDataStandardizationService.BATCH_SIZE);
    }

    @Test
    void shouldKeepFetchingBatchesUntilLastBatchIsPartial() {
        when(standardizationPort.standardizeAllWheelDrive(CarDataStandardizationService.BATCH_SIZE))
                .thenReturn(CarDataStandardizationService.BATCH_SIZE)
                .thenReturn(CarDataStandardizationService.BATCH_SIZE)
                .thenReturn(120);

        service.standardizeAllWheelDrive();

        verify(standardizationPort, times(3)).standardizeAllWheelDrive(CarDataStandardizationService.BATCH_SIZE);
    }

    @Test
    void shouldStopImmediatelyWhenNothingToProcess() {
        when(standardizationPort.standardizeAllWheelDrive(CarDataStandardizationService.BATCH_SIZE))
                .thenReturn(0);

        service.standardizeAllWheelDrive();

        verify(standardizationPort, times(1)).standardizeAllWheelDrive(CarDataStandardizationService.BATCH_SIZE);
    }

    @Test
    void shouldStopAfterFirstMakeCasingBatchWhenFewerRowsThanBatchSizeAreProcessed() {
        when(standardizationPort.standardizeMakeCasing(CarDataStandardizationService.BATCH_SIZE))
                .thenReturn(3);

        service.standardizeMakeCasing();

        verify(standardizationPort, times(1)).standardizeMakeCasing(CarDataStandardizationService.BATCH_SIZE);
    }

    @Test
    void shouldKeepFetchingMakeCasingBatchesUntilLastBatchIsPartial() {
        when(standardizationPort.standardizeMakeCasing(CarDataStandardizationService.BATCH_SIZE))
                .thenReturn(CarDataStandardizationService.BATCH_SIZE)
                .thenReturn(CarDataStandardizationService.BATCH_SIZE)
                .thenReturn(120);

        service.standardizeMakeCasing();

        verify(standardizationPort, times(3)).standardizeMakeCasing(CarDataStandardizationService.BATCH_SIZE);
    }

    @Test
    void shouldStopImmediatelyWhenNoMakeCasingToProcess() {
        when(standardizationPort.standardizeMakeCasing(CarDataStandardizationService.BATCH_SIZE))
                .thenReturn(0);

        service.standardizeMakeCasing();

        verify(standardizationPort, times(1)).standardizeMakeCasing(CarDataStandardizationService.BATCH_SIZE);
    }

    @Test
    void shouldStopAfterFirstModelCasingBatchWhenFewerRowsThanBatchSizeAreProcessed() {
        when(standardizationPort.standardizeModelCasing(CarDataStandardizationService.BATCH_SIZE))
                .thenReturn(3);

        service.standardizeModelCasing();

        verify(standardizationPort, times(1)).standardizeModelCasing(CarDataStandardizationService.BATCH_SIZE);
    }

    @Test
    void shouldKeepFetchingModelCasingBatchesUntilLastBatchIsPartial() {
        when(standardizationPort.standardizeModelCasing(CarDataStandardizationService.BATCH_SIZE))
                .thenReturn(CarDataStandardizationService.BATCH_SIZE)
                .thenReturn(CarDataStandardizationService.BATCH_SIZE)
                .thenReturn(120);

        service.standardizeModelCasing();

        verify(standardizationPort, times(3)).standardizeModelCasing(CarDataStandardizationService.BATCH_SIZE);
    }

    @Test
    void shouldStopImmediatelyWhenNoModelCasingToProcess() {
        when(standardizationPort.standardizeModelCasing(CarDataStandardizationService.BATCH_SIZE))
                .thenReturn(0);

        service.standardizeModelCasing();

        verify(standardizationPort, times(1)).standardizeModelCasing(CarDataStandardizationService.BATCH_SIZE);
    }
}
