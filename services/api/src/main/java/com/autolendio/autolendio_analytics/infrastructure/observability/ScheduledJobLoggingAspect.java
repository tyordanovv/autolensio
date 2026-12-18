package com.autolendio.autolendio_analytics.infrastructure.observability;

import com.autolendio.autolendio_analytics.domain.port.in.admin.TeamAlertUseCase;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Start, finish and failure lines for every cron job, so a job that never ran, hung or died is visible in the
 * logs. Spring opens a new trace for each scheduled run before this advice executes, so all three lines (and
 * everything the job logs in between) share one trace id. A failure is also posted to the team chat
 * ({@link TeamAlertUseCase#jobFailed}, which never throws), so the job's own exception is still what Spring sees.
 */
@Aspect
@Component
@Slf4j
public class ScheduledJobLoggingAspect {

    /** Looked up at failure time: an aspect is built before the services it would otherwise pull in early. */
    private final ObjectProvider<TeamAlertUseCase> alerts;

    @Autowired
    public ScheduledJobLoggingAspect(ObjectProvider<TeamAlertUseCase> alerts) {
        this.alerts = alerts;
    }

    ScheduledJobLoggingAspect() {
        this(null);
    }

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
            TeamAlertUseCase alertUseCase = alerts == null ? null : alerts.getIfAvailable();
            if (alertUseCase != null) {
                alertUseCase.jobFailed(job, failure, MDC.get("traceId"));
            }
            throw failure;
        }
    }

    private static long elapsedMillis(long startNanos) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
    }
}
