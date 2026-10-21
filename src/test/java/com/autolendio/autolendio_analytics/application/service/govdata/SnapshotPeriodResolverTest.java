package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.SnapshotPeriod;
import com.autolendio.autolendio_analytics.application.dto.govdata.SourceDataset;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SnapshotPeriodResolverTest {

    private static SourceDataset dataset(String name, String description, String... resourceNames) {
        List<SourceDataset.SourceResource> resources = java.util.Arrays.stream(resourceNames)
                .map(n -> new SourceDataset.SourceResource("uri-" + n.hashCode(), n))
                .toList();
        return new SourceDataset("ds", name, description, null, resources);
    }

    @Test
    void prefersThePeriodStatedInTheFirstRegistrationTableName() {
        SourceDataset ds = dataset("Регистрирани ППС - месец септември 2020", "",
                "първоначално регистрирани ППС в страната по марка, модел и категория разделени на нови и употребявани в периода от 01.01.2020 до 30.09.2020");

        assertEquals(new SnapshotPeriod(LocalDate.of(2020, 1, 1), LocalDate.of(2020, 9, 30)),
                SnapshotPeriodResolver.resolve(ds).orElseThrow());
    }

    @Test
    void fallsBackToTheDescription() {
        SourceDataset ds = dataset("Регистрирани ППС към дата 01.10.2026",
                "10. Първоначално регистрирани ППС ... за период от 01.01.2026 до 30.09.2026.",
                "10. Първоначално регистрирани ППС в страната по марка, модел и категория разделени на нови и употребявани");

        SnapshotPeriod period = SnapshotPeriodResolver.resolve(ds).orElseThrow();

        assertEquals(LocalDate.of(2026, 9, 30), period.to());
        assertFalse(period.coversSingleMonth());
    }

    @Test
    void readsAnAsOfDateAsTheYearUpToTheDayBefore() {
        SourceDataset ds = dataset("Регистрирани ППС към дата 01.01.2024", "без дати",
                "8) Първоначално регистрирани ППС в страната по марка, модел и категория разделени на нови и употребявани");

        assertEquals(new SnapshotPeriod(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 12, 31)),
                SnapshotPeriodResolver.resolve(ds).orElseThrow());
    }

    @Test
    void neverGuessesFromAPublicationMonthName() {
        SourceDataset ds = dataset("Регистрирани ППС - месец юни 2021", "обобщена информация", "по марка и категория");

        assertTrue(SnapshotPeriodResolver.resolve(ds).isEmpty());
    }

    @Test
    void aJanuarySnapshotCoversASingleMonth() {
        SourceDataset ds = dataset("Регистрирани ППС към дата 01.02.2026", "", "10. Първоначално регистрирани ППС в страната по марка, модел и категория");

        assertTrue(SnapshotPeriodResolver.resolve(ds).orElseThrow().coversSingleMonth());
    }
}
