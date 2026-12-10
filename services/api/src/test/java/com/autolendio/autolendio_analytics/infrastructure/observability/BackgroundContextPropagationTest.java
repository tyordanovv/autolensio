package com.autolendio.autolendio_analytics.infrastructure.observability;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** A trace only follows work onto another thread if that thread's executor carries it over. */
class BackgroundContextPropagationTest {

    private final ObservationRegistry registry = ObservationRegistry.create();

    @BeforeEach
    void enableObservations() {
        registry.observationConfig().observationHandler(context -> true);
    }

    @Test
    void workerTasksRunUnderTheObservationThatSubmittedThem() throws Exception {
        ExecutorService worker = TracedExecutors.singleThread("traced-worker");
        Observation observation = Observation.start("request", registry);
        try (Observation.Scope ignored = observation.openScope()) {
            assertSame(observation, worker.submit(registry::getCurrentObservation).get(5, TimeUnit.SECONDS));
        } finally {
            observation.stop();
        }

        assertNull(worker.submit(registry::getCurrentObservation).get(5, TimeUnit.SECONDS),
                "a task submitted outside any trace must not inherit the previous one");
        assertEquals("traced-worker", worker.submit(() -> Thread.currentThread().getName()).get(5, TimeUnit.SECONDS));
        assertTrue(worker.submit(() -> Thread.currentThread().isDaemon()).get(5, TimeUnit.SECONDS));
        worker.shutdownNow();
    }

    @Test
    void asyncMethodsRunUnderTheObservationThatCalledThem() throws Exception {
        var executor = new AsyncTracingConfig().getAsyncExecutor();
        var seen = new CompletableFuture<Observation>();
        Observation observation = Observation.start("request", registry);
        try (Observation.Scope ignored = observation.openScope()) {
            executor.execute(() -> seen.complete(registry.getCurrentObservation()));
            assertSame(observation, seen.get(5, TimeUnit.SECONDS));
        } finally {
            observation.stop();
        }
    }
}
