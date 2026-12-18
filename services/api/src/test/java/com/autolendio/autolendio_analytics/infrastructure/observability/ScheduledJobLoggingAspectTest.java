package com.autolendio.autolendio_analytics.infrastructure.observability;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import com.autolendio.autolendio_analytics.domain.port.in.admin.TeamAlertUseCase;
import com.autolendio.autolendio_analytics.support.LogCapture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScheduledJobLoggingAspectTest {

    static class Jobs {
        int runs;

        @Scheduled(cron = "0 0 3 * * *")
        public void nightly() {
            runs++;
        }

        @Scheduled(cron = "${some.cron:0 0 3 * * *}")
        public void broken() {
            throw new IllegalStateException("boom");
        }

        @Scheduled(fixedDelay = 5000)
        public void poller() {
            runs++;
        }
    }

    private final Jobs target = new Jobs();
    private Jobs jobs;
    private LogCapture logs;

    @BeforeEach
    void setUp() {
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(new ScheduledJobLoggingAspect());
        jobs = factory.getProxy();
        logs = LogCapture.of(ScheduledJobLoggingAspect.class);
    }

    @AfterEach
    void release() {
        logs.close();
    }

    @Test
    void logsTheStartAndFinishOfACronJob() {
        jobs.nightly();

        assertEquals(1, target.runs);
        assertEquals(2, logs.events().size());
        assertEquals("Job started: job=Jobs.nightly", logs.events().get(0).getFormattedMessage());
        assertTrue(logs.events().get(1).getFormattedMessage().matches("Job finished: job=Jobs.nightly durationMs=\\d+"));
    }

    @Test
    void logsAFailureWithItsStackTraceAndRethrows() {
        IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> jobs.broken());

        assertEquals("boom", thrown.getMessage());
        ILoggingEvent failure = logs.events().getLast();
        assertEquals(Level.ERROR, failure.getLevel());
        assertTrue(failure.getFormattedMessage().matches("Job failed: job=Jobs.broken durationMs=\\d+"));
        assertEquals("boom", failure.getThrowableProxy().getMessage());
    }

    @Test
    @SuppressWarnings("unchecked")
    void tellsTheTeamChatWhenACronJobFails() {
        TeamAlertUseCase alerts = mock(TeamAlertUseCase.class);
        ObjectProvider<TeamAlertUseCase> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(alerts);
        AspectJProxyFactory factory = new AspectJProxyFactory(new Jobs());
        factory.addAspect(new ScheduledJobLoggingAspect(provider));
        Jobs alerting = factory.getProxy();

        assertThrows(IllegalStateException.class, alerting::broken);
        alerting.nightly();
        alerting.poller();

        verify(alerts).jobFailed(eq("Jobs.broken"), any(IllegalStateException.class), any());
        verify(alerts, never()).jobFailed(eq("Jobs.nightly"), any(), any());
    }

    @Test
    void leavesFixedDelayPollersOutOfTheLog() {
        jobs.poller();

        assertEquals(1, target.runs);
        assertTrue(logs.events().isEmpty());
    }
}
