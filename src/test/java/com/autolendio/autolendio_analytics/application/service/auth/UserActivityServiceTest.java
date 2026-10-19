package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.domain.port.out.auth.UserActivityCommandPort;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class UserActivityServiceTest {

    private final UserActivityCommandPort port = mock(UserActivityCommandPort.class);
    private final UserActivityService service = new UserActivityService(port);

    @Test
    void writesAtMostOncePerIntervalPerUser() {
        service.recordActivity("u-1");
        service.recordActivity("u-1");
        service.recordActivity("u-2");

        verify(port, times(1)).touchLastSeen(eq("u-1"), any(), any());
        verify(port, times(1)).touchLastSeen(eq("u-2"), any(), any());
    }

    @Test
    void aFailedWriteNeverFailsTheRequest() {
        doThrow(new RuntimeException("db down")).when(port).touchLastSeen(any(), any(), any());

        service.recordActivity("u-1");
    }
}
