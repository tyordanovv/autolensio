package com.autolendio.autolendio_analytics.application.service.system;

import com.autolendio.autolendio_analytics.domain.port.out.system.DataRetentionPort;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;

class DataRetentionServiceTest {

    private final DataRetentionPort retention = mock(DataRetentionPort.class);
    private final DataRetentionService service = new DataRetentionService(retention);

    /** The periods are the ones the privacy policy states; the accounts go last (see the class). */
    @Test
    void purgesEachKindOfDataAfterItsPeriodAndAccountsLast() {
        service.purgeExpired();

        InOrder order = inOrder(retention);
        order.verify(retention).deleteExpiredOneTimeTokens(7);
        order.verify(retention).deleteAnalyticsUsage(24);
        order.verify(retention).deleteConsumerLeads(12);
        order.verify(retention).deleteTransportHistory(24);
        order.verify(retention).clearDealerIdentity(24);
        order.verify(retention).deleteUnverifiedAccounts(30);
        order.verifyNoMoreInteractions();
    }
}
