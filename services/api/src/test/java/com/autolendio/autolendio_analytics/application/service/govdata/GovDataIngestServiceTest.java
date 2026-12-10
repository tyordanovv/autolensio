package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.RegistrationFlow;
import com.autolendio.autolendio_analytics.application.dto.govdata.SnapshotRecord;
import com.autolendio.autolendio_analytics.application.dto.govdata.SourceDataset;
import com.autolendio.autolendio_analytics.domain.model.govdata.RegistrationMeasure;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.GovModelAliasAdminUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.EurostatObservationPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.EurostatSourcePort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.GovRegistrationCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.GovRegistrationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.RegistrationSourcePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GovDataIngestServiceTest {

    private final java.util.List<Object> published = new java.util.ArrayList<>();

    private static final String FIRST_REG_NAME = "10. Първоначално регистрирани ППС в страната по марка, модел и категория разделени на нови и употребявани";

    @Mock private RegistrationSourcePort source;
    @Mock private GovRegistrationCommandPort commandPort;
    @Mock private GovRegistrationQueryPort queryPort;
    @Mock private GovModelAliasAdminUseCase aliases;
    @Mock private EurostatSourcePort eurostat;
    @Mock private EurostatObservationPort eurostatStore;

    private final Map<String, List<List<String>>> tables = new HashMap<>();
    private final List<SourceDataset> datasets = new ArrayList<>();
    private GovDataIngestService service;

    @BeforeEach
    void setUp() {
        service = new GovDataIngestService(source, commandPort, queryPort, aliases, eurostat, eurostatStore,
                new DirectExecutor(), Clock.fixed(Instant.parse("2026-10-18T06:30:00Z"), ZoneOffset.UTC), published::add);
        lenient().when(source.listRegistrationDatasets()).thenReturn(datasets);
        lenient().when(source.fetchTable(anyString())).thenAnswer(inv -> tables.get(inv.<String>getArgument(0)));
        lenient().when(queryPort.findRecentSnapshots(anyInt())).thenReturn(List.of());
    }

    /** A snapshot "към дата 01.MM.YYYY" whose first-registration table holds one Golf used-count. */
    private void snapshot(String uri, String asOf, int golfUsedYtd, Instant updatedAt) {
        String resourceUri = uri + "-r10";
        datasets.add(new SourceDataset(uri, "Регистрирани ППС към дата " + asOf, "", updatedAt,
                List.of(new SourceDataset.SourceResource(resourceUri, FIRST_REG_NAME))));
        tables.put(resourceUri, List.of(
                List.of("МАРКА", "МОДЕЛ", "M1-нови", "M1-употр.", "M1-други"),
                List.of("ФОЛКСВАГЕН", "ФОЛКСВАГЕН ГОЛФ", "0", String.valueOf(golfUsedYtd), "0")));
    }

    @SuppressWarnings("unchecked")
    private List<RegistrationFlow> ingestedFlows(int call, ArgumentCaptor<YearMonth> months, ArgumentCaptor<Integer> covered) {
        ArgumentCaptor<Collection<RegistrationFlow>> flows = ArgumentCaptor.forClass(Collection.class);
        verify(commandPort, atLeast(call + 1)).saveIngestedSnapshot(any(), months.capture(), covered.capture(), any(), flows.capture());
        return new ArrayList<>(flows.getAllValues().get(call));
    }

    @Test
    void firstEverRunIngestsOnlyTheNewestSnapshotDiffedAgainstTheMonthBefore() {
        snapshot("aug", "01.09.2026", 6051, null);
        snapshot("sep", "01.10.2026", 6794, null);
        when(queryPort.findIngestedDatasetUris(GovDataIngestService.SOURCE)).thenReturn(Set.of());

        service.ingestNew("TEST");

        ArgumentCaptor<YearMonth> months = ArgumentCaptor.forClass(YearMonth.class);
        ArgumentCaptor<Integer> covered = ArgumentCaptor.forClass(Integer.class);
        List<RegistrationFlow> flows = ingestedFlows(0, months, covered);
        verify(commandPort, times(1)).saveIngestedSnapshot(any(), any(), anyInt(), any(), any());
        assertEquals(YearMonth.of(2026, 9), months.getValue());
        assertEquals(1, covered.getValue());
        assertEquals(743, flows.get(0).registrations());
        verify(aliases).suggestMissing();
        // Market signals react to this, so new МВР data reaches the screen the same day.
        assertEquals(List.of(new com.autolendio.autolendio_analytics.domain.model.govdata.GovDataIngested("TEST", 1)), published);
    }

    @Test
    void laterRunsIngestOnlyWhatIsNewerThanTheLatestIngested() {
        snapshot("jul", "01.08.2026", 5000, null);
        snapshot("aug", "01.09.2026", 6051, null);
        snapshot("sep", "01.10.2026", 6794, null);
        when(queryPort.findIngestedDatasetUris(GovDataIngestService.SOURCE)).thenReturn(Set.of("jul"));

        service.ingestNew("TEST");

        ArgumentCaptor<SnapshotRecord> records = ArgumentCaptor.forClass(SnapshotRecord.class);
        verify(commandPort, times(2)).saveIngestedSnapshot(records.capture(), any(), anyInt(), any(), any());
        assertEquals(List.of("aug", "sep"), records.getAllValues().stream().map(SnapshotRecord::datasetUri).toList());
    }

    @Test
    void aJanuarySnapshotIsItsOwnFlowAndDownloadsNothingElse() {
        snapshot("dec", "01.01.2026", 90000, null);
        snapshot("jan", "01.02.2026", 700, null);
        when(queryPort.findIngestedDatasetUris(GovDataIngestService.SOURCE)).thenReturn(Set.of("dec"));

        service.ingestNew("TEST");

        ArgumentCaptor<YearMonth> months = ArgumentCaptor.forClass(YearMonth.class);
        ArgumentCaptor<Integer> covered = ArgumentCaptor.forClass(Integer.class);
        assertEquals(700, ingestedFlows(0, months, covered).get(0).registrations());
        assertEquals(YearMonth.of(2026, 1), months.getValue());
        verify(source, never()).fetchTable("dec-r10");
    }

    @Test
    void aMissingMonthUpstreamIsBridgedAndRecordedAsTwoMonths() {
        snapshot("jul", "01.08.2026", 5000, null);
        snapshot("sep", "01.10.2026", 6794, null);
        when(queryPort.findIngestedDatasetUris(GovDataIngestService.SOURCE)).thenReturn(Set.of("jul"));

        service.ingestNew("TEST");

        ArgumentCaptor<YearMonth> months = ArgumentCaptor.forClass(YearMonth.class);
        ArgumentCaptor<Integer> covered = ArgumentCaptor.forClass(Integer.class);
        assertEquals(1794, ingestedFlows(0, months, covered).get(0).registrations());
        assertEquals(2, covered.getValue());
    }

    @Test
    void whenAPeriodWasPublishedTwiceTheLaterUpdateWins() {
        snapshot("jan-old", "01.02.2026", 650, Instant.parse("2026-02-05T10:00:00Z"));
        snapshot("jan-new", "01.02.2026", 700, Instant.parse("2026-03-06T10:00:00Z"));

        List<GovDataIngestService.Candidate> candidates = service.candidates();

        assertEquals(1, candidates.size());
        assertEquals("jan-new", candidates.get(0).dataset().uri());
    }

    @Test
    void oneFailingSnapshotIsRecordedAndTheRunCarriesOn() {
        snapshot("jul", "01.08.2026", 5000, null);
        snapshot("aug", "01.09.2026", 6051, null);
        snapshot("sep", "01.10.2026", 6794, null);
        when(queryPort.findIngestedDatasetUris(GovDataIngestService.SOURCE)).thenReturn(Set.of("jul"));
        when(source.fetchTable("aug-r10")).thenThrow(new IllegalStateException("portal timeout"));

        service.ingestNew("TEST");

        // August fails; September needs August as its baseline, so it fails too rather than storing a
        // "September" that silently holds two months. Both are recorded and retried by the next run.
        ArgumentCaptor<SnapshotRecord> failed = ArgumentCaptor.forClass(SnapshotRecord.class);
        verify(commandPort, times(2)).saveSnapshotOutcome(failed.capture());
        assertEquals(List.of("aug", "sep"), failed.getAllValues().stream().map(SnapshotRecord::datasetUri).toList());
        assertTrue(failed.getAllValues().stream().allMatch(r -> r.status() == SnapshotRecord.Status.FAILED));
        verify(commandPort, never()).saveIngestedSnapshot(any(), any(), anyInt(), any(), any());
        assertNotNull(service.status().lastError());
    }

    @Test
    void anUnreadableBaselineNeverTurnsAYearToDateIntoOneMonth() {
        // January 2026 was re-published with a table the parser cannot read; February must not diff
        // against "nothing" and store January + February as February.
        snapshot("dec", "01.01.2026", 200000, null);
        snapshot("jan", "01.02.2026", 15000, null);
        snapshot("feb", "01.03.2026", 32876, null);
        tables.put("jan-r10", List.of(List.of("", "", ""), List.of("x", "y", "z")));
        when(queryPort.findIngestedDatasetUris(GovDataIngestService.SOURCE)).thenReturn(Set.of("dec"));

        service.ingestNew("TEST");

        ArgumentCaptor<SnapshotRecord> records = ArgumentCaptor.forClass(SnapshotRecord.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<RegistrationFlow>> flows = ArgumentCaptor.forClass(Collection.class);
        verify(commandPort, times(2)).saveIngestedSnapshot(records.capture(), any(), anyInt(), any(), flows.capture());
        assertTrue(flows.getAllValues().stream().allMatch(Collection::isEmpty), "no flows from or against the unreadable table");
        assertTrue(records.getAllValues().get(1).notes().contains("no readable table"));
    }

    @Test
    void backfillTakesEverythingNotYetIngestedFromTheGivenMonth() {
        snapshot("jul", "01.08.2026", 5000, null);
        snapshot("aug", "01.09.2026", 6051, null);
        snapshot("sep", "01.10.2026", 6794, null);
        when(queryPort.findIngestedDatasetUris(GovDataIngestService.SOURCE)).thenReturn(Set.of("sep"));

        service.startBackfill(YearMonth.of(2026, 8));

        ArgumentCaptor<SnapshotRecord> records = ArgumentCaptor.forClass(SnapshotRecord.class);
        verify(commandPort, times(1)).saveIngestedSnapshot(records.capture(), any(), anyInt(), eq(Set.of(RegistrationMeasure.FIRST_REG)), any());
        assertEquals("aug", records.getValue().datasetUri());
        assertFalse(service.status().running());
    }

    /** Runs submitted work inline, so a backfill finishes before startBackfill returns. */
    private static final class DirectExecutor extends AbstractExecutorService {
        @Override public void execute(Runnable command) { command.run(); }
        @Override public void shutdown() { }
        @Override public List<Runnable> shutdownNow() { return List.of(); }
        @Override public boolean isShutdown() { return false; }
        @Override public boolean isTerminated() { return false; }
        @Override public boolean awaitTermination(long timeout, TimeUnit unit) { return true; }
    }
}
