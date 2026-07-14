package com.autolendio.autolendio_analytics.application.dto.scraper;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StartScrapeRunCommandTest {

    @Test
    void shouldTreatEmptySelectionAsFullRun() {
        StartScrapeRunCommand command = StartScrapeRunCommand.of(null, null, null);

        assertTrue(command.isFullRun());
        assertTrue(command.makes().isEmpty());
        assertNull(command.model());
    }

    @Test
    void shouldMergeSingularMakeIntoMakes() {
        StartScrapeRunCommand command = StartScrapeRunCommand.of("BMW", "X3", null);

        assertEquals(List.of("BMW"), command.makes());
        assertEquals("X3", command.model());
        assertFalse(command.isFullRun());
    }

    @Test
    void shouldAcceptCommaSeparatedMakes() {
        StartScrapeRunCommand command = StartScrapeRunCommand.of(null, null, List.of("BMW,Audi"));

        assertEquals(List.of("BMW", "Audi"), command.makes());
    }

    @Test
    void shouldTrimAndDropBlanks() {
        StartScrapeRunCommand command = StartScrapeRunCommand.of(null, null, List.of("  BMW  ", "", "  ", "Audi"));

        assertEquals(List.of("BMW", "Audi"), command.makes());
    }

    // The scraper matches case-insensitively, so "BMW" and "bmw" are one endpoint — sending both
    // would inflate the endpoint count our finish estimate is built on.
    @Test
    void shouldDeduplicateMakesCaseInsensitivelyKeepingTheCallersCasing() {
        StartScrapeRunCommand command = StartScrapeRunCommand.of("BMW", null, List.of("bmw", "Audi", "AUDI"));

        assertEquals(List.of("BMW", "Audi"), command.makes());
    }

    @Test
    void shouldTolerateNullElementsInMakes() {
        StartScrapeRunCommand command = StartScrapeRunCommand.of(null, null, Arrays.asList("BMW", null));

        assertEquals(List.of("BMW"), command.makes());
    }

    @Test
    void shouldTreatBlankModelAsAbsent() {
        StartScrapeRunCommand command = StartScrapeRunCommand.of("BMW", "   ", null);

        assertNull(command.model());
        assertEquals(List.of("BMW"), command.makes());
    }

    // A model is only unambiguous against exactly one make — reject the rest before we bother the
    // scraper with it.
    @Test
    void shouldRejectModelWithoutAMake() {
        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> StartScrapeRunCommand.of(null, "X3", null));

        assertEquals("'model' requires exactly one 'make'", thrown.getMessage());
    }

    @Test
    void shouldRejectModelWithSeveralMakes() {
        assertThrows(IllegalArgumentException.class,
                () -> StartScrapeRunCommand.of(null, "X3", List.of("BMW", "Audi")));
    }
}
