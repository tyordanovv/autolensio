package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer.CarOfferStandardizationAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.CarOfferEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CarOfferStandardizationAdapterTest {

    @Mock
    private CarOfferAnalyticsRepository repository;

    @InjectMocks
    private CarOfferStandardizationAdapter adapter;

    private CarOfferEntity entityWithExtras(Map<String, Object> carExtras) {
        return CarOfferEntity.builder()
                .platformId("PLATFORM-1")
                .make("BMW")
                .model("X5")
                .carExtras(carExtras)
                .build();
    }

    @Test
    void shouldSetAllWheelDriveTrueWhenExtrasContain4x4() {
        Map<String, Object> carExtras = new HashMap<>();
        carExtras.put("drivetrain", List.of("4x4", "other value"));
        CarOfferEntity entity = entityWithExtras(carExtras);

        when(repository.findByAllWheelDriveIsNull(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entity)));

        int updated = adapter.standardizeAllWheelDrive(500);

        assertEquals(1, updated);
        assertTrue(entity.getAllWheelDrive());
        verify(repository).saveAll(List.of(entity));
    }

    @Test
    void shouldMatch4x4CaseInsensitively() {
        Map<String, Object> carExtras = new HashMap<>();
        carExtras.put("drivetrain", List.of("4X4"));
        CarOfferEntity entity = entityWithExtras(carExtras);

        when(repository.findByAllWheelDriveIsNull(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entity)));

        adapter.standardizeAllWheelDrive(500);

        assertTrue(entity.getAllWheelDrive());
    }

    @Test
    void shouldSetAllWheelDriveFalseWhenExtrasDoNotContain4x4() {
        Map<String, Object> carExtras = new HashMap<>();
        carExtras.put("drivetrain", List.of("front wheel drive"));
        CarOfferEntity entity = entityWithExtras(carExtras);

        when(repository.findByAllWheelDriveIsNull(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entity)));

        adapter.standardizeAllWheelDrive(500);

        assertFalse(entity.getAllWheelDrive());
    }

    @Test
    void shouldSetAllWheelDriveFalseWhenExtrasAreEmpty() {
        CarOfferEntity entity = entityWithExtras(new HashMap<>());

        when(repository.findByAllWheelDriveIsNull(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entity)));

        adapter.standardizeAllWheelDrive(500);

        assertFalse(entity.getAllWheelDrive());
    }

    @Test
    void shouldSetAllWheelDriveFalseWhenExtrasAreNull() {
        CarOfferEntity entity = entityWithExtras(null);

        when(repository.findByAllWheelDriveIsNull(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entity)));

        adapter.standardizeAllWheelDrive(500);

        assertFalse(entity.getAllWheelDrive());
    }

    @Test
    void shouldIgnoreNonListExtraValuesWhenScanningFor4x4() {
        Map<String, Object> carExtras = new HashMap<>();
        carExtras.put("note", "contains 4x4 as plain text, not in a list");
        CarOfferEntity entity = entityWithExtras(carExtras);

        when(repository.findByAllWheelDriveIsNull(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entity)));

        adapter.standardizeAllWheelDrive(500);

        assertFalse(entity.getAllWheelDrive());
    }

    @Test
    void shouldReturnZeroAndSkipSaveWhenNoRowsToProcess() {
        when(repository.findByAllWheelDriveIsNull(any(Pageable.class)))
                .thenReturn(Page.empty());

        int updated = adapter.standardizeAllWheelDrive(500);

        assertEquals(0, updated);
        verify(repository).findByAllWheelDriveIsNull(any(Pageable.class));
        verifyNoMoreInteractions(repository);
    }
}
