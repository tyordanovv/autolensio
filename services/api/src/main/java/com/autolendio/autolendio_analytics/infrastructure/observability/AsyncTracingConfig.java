package com.autolendio.autolendio_analytics.infrastructure.observability;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.core.task.support.ContextPropagatingTaskDecorator;
import org.springframework.scheduling.annotation.AsyncConfigurer;

import java.util.concurrent.Executor;

/**
 * Runs {@code @Async} methods under the caller's trace, so the emails a request sends log with its trace id.
 *
 * <p>Boot's pooled {@code applicationTaskExecutor} backs off in this app because the STOMP broker defines
 * executors of its own, so {@code @Async} has always fallen back to one new thread per call. This keeps that
 * behaviour and only adds the context propagation.
 */
@Configuration
public class AsyncTracingConfig implements AsyncConfigurer {

    @Override
    public Executor getAsyncExecutor() {
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("async-");
        executor.setTaskDecorator(new ContextPropagatingTaskDecorator());
        return executor;
    }
}
