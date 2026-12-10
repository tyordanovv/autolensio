package com.autolendio.autolendio_analytics.infrastructure.observability;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Start, finish and failure lines for every cron job, so a job that never ran, hung or died is visible in the
 * logs. Spring opens a new trace for each scheduled run before this advice executes, so all three lines (and
 * everything the job logs in between) share one trace id.
 */
@Aspect
@Component
@Slf4j
public class ScheduledJobLoggingAspect {

    @Around("@annotation(scheduled)")
    public Object logRun(ProceedingJoinPoint joinPoint, Scheduled scheduled) throws Throwable {
        // Fixed-delay pollers (the 5s system-state push) would flood the log; Spring still logs their failures.
        if (scheduled.cron().isEmpty()) {
            return joinPoint.proceed();
        }

        String job = joinPoint.getSignature().getDeclaringType().getSimpleName()
                + "." + joinPoint.getSignature().getName();
        long startNanos = System.nanoTime();
        log.info("Job started: job={}", job);
        try {
            Object result = joinPoint.proceed();
            log.info("Job finished: job={} durationMs={}", job, elapsedMillis(startNanos));
            return result;
        } catch (Throwable failure) {
            log.error("Job failed: job={} durationMs={}", job, elapsedMillis(startNanos), failure);
            throw failure;
        }
    }

    private static long elapsedMillis(long startNanos) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
    }
}
