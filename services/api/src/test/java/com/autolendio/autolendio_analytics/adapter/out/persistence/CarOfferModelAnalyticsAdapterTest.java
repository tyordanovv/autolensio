package com.autolendio.autolendio_analytics.adapter.out.persistence;

import com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer.CarOfferModelAnalyticsAdapter;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model.ActiveCarRawProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model.SoldCarRawProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.model.ActiveCarRaw;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.application.dto.model.SoldCarRaw;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class CarOfferModelAnalyticsAdapterTest {

    @Mock
    private CarOfferAnalyticsRepository repository;

    @InjectMocks
    private CarOfferModelAnalyticsAdapter adapter;

    @Test
    void findSoldOffers_mapsProjectionToRecord() {
        var filter = CarOfferFilterQuery.builder().make("BMW").model("320d").build();

        SoldCarRawProjection projection = Mockito.mock(SoldCarRawProjection.class);
        Mockito.when(projection.getEngine()).thenReturn("Diesel");
        Mockito.when(projection.getGearbox()).thenReturn("Manual");
        Mockito.when(projection.getKm()).thenReturn(85000);
        Mockito.when(projection.getLastPrice()).thenReturn(new BigDecimal("18000"));
        Mockito.when(projection.getListingCreatedAt()).thenReturn(LocalDate.of(2024, 1, 1));
        Mockito.when(projection.getSoldDate()).thenReturn(LocalDate.of(2024, 2, 1));

        Mockito.when(repository.findSoldOffers(filter)).thenReturn(List.of(projection));

        List<SoldCarRaw> result = adapter.findSoldOffers(filter);

        assertEquals(1, result.size());
        SoldCarRaw raw = result.getFirst();
        assertEquals("Diesel",              raw.engine());
        assertEquals("Manual",              raw.gearbox());
        assertEquals(85000,                 raw.km());
        assertEquals(new BigDecimal("18000"), raw.lastPrice());
        assertEquals(LocalDate.of(2024, 1, 1), raw.listingCreatedAt());
        assertEquals(LocalDate.of(2024, 2, 1), raw.soldDate());
    }

    @Test
    void findSoldOffers_handlesNullableFields() {
        var filter = CarOfferFilterQuery.builder().make("BMW").model("320d").build();

        SoldCarRawProjection projection = Mockito.mock(SoldCarRawProjection.class);
        Mockito.when(projection.getEngine()).thenReturn(null);
        Mockito.when(projection.getGearbox()).thenReturn(null);
        Mockito.when(projection.getKm()).thenReturn(null);
        Mockito.when(projection.getLastPrice()).thenReturn(null);
        Mockito.when(projection.getListingCreatedAt()).thenReturn(null);
        Mockito.when(projection.getSoldDate()).thenReturn(LocalDate.of(2024, 2, 1));

        Mockito.when(repository.findSoldOffers(filter)).thenReturn(List.of(projection));

        List<SoldCarRaw> result = adapter.findSoldOffers(filter);

        assertEquals(1, result.size());
        SoldCarRaw raw = result.getFirst();
        assertNull(raw.engine());
        assertNull(raw.gearbox());
        assertNull(raw.km());
        assertNull(raw.lastPrice());
        assertNull(raw.listingCreatedAt());
    }

    @Test
    void findSoldOffers_emptyRepository_returnsEmptyList() {
        var filter = CarOfferFilterQuery.builder().make("BMW").model("320d").build();
        Mockito.when(repository.findSoldOffers(filter)).thenReturn(List.of());

        assertTrue(adapter.findSoldOffers(filter).isEmpty());
    }

    @Test
    void findActiveOffers_mapsProjectionToRecord() {
        var filter = CarOfferFilterQuery.builder().make("BMW").model("320d").build();

        ActiveCarRawProjection projection = Mockito.mock(ActiveCarRawProjection.class);
        Mockito.when(projection.getEngine()).thenReturn("diesel");
        Mockito.when(projection.getGearbox()).thenReturn("automatic");
        Mockito.when(projection.getKm()).thenReturn(60000);
        Mockito.when(projection.getLastPrice()).thenReturn(new BigDecimal("21000"));

        Mockito.when(repository.findActiveOffers(filter)).thenReturn(List.of(projection));

        List<ActiveCarRaw> result = adapter.findActiveOffers(filter);

        assertEquals(1, result.size());
        ActiveCarRaw raw = result.getFirst();
        assertEquals("diesel", raw.engine());
        assertEquals("automatic", raw.gearbox());
        assertEquals(60000, raw.km());
        assertEquals(new BigDecimal("21000"), raw.lastPrice());
    }
}
