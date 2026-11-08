package com.autolendio.autolendio_analytics.infrastructure.observability;

import io.micrometer.context.ContextExecutorService;
import io.micrometer.context.ContextSnapshotFactory;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Background workers whose tasks log under the trace of whoever submitted them. */
public final class TracedExecutors {

    private TracedExecutors() {
    }

    /** One daemon thread, so a long-running task never blocks shutdown. */
    public static ExecutorService singleThread(String threadName) {
        ExecutorService worker = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, threadName);
            thread.setDaemon(true);
            return thread;
        });
        return ContextExecutorService.wrap(worker, ContextSnapshotFactory.builder().build());
    }
}
