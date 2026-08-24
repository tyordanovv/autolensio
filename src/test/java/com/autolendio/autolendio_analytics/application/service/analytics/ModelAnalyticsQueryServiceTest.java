package com.autolendio.autolendio_analytics.application.service.analytics;

import com.autolendio.autolendio_analytics.application.dto.model.ModelAnalyticsQuery;
import com.autolendio.autolendio_analytics.domain.exception.analytics.UsageLimitExceededException;
import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.CarOfferModelAnalyticsQueryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class ModelAnalyticsQueryServiceTest {

    private static final String USER_ID = "user-1";

    @Mock
    private CarOfferModelAnalyticsQueryPort analyticsQueryPort;

    @Mock
    private UsageTrackingService usageTrackingService;

    private final ModelAnalyticsQuery query = new ModelAnalyticsQuery(
            "BMW", "320d", "G01", null, null, null, null, null, null, null, null, null);

    private ModelAnalyticsQueryService service(boolean quotaEnforced) {
        return new ModelAnalyticsQueryService(
                analyticsQueryPort,
                new SoldCarAnalyticsCalculator(new ConfigStatsFactory(5, 15, 5, 15, 12, 90)),
                usageTrackingService,
                quotaEnforced);
    }

    private static UserSubscriptionPlan freePlan() {
        return UserSubscriptionPlan.builder()
                .userId(USER_ID)
                .planType(UserSubscriptionPlan.PlanType.FREE)
                .modelLimitPerMonth(UserSubscriptionPlan.PlanType.FREE.getModelLimit())
                .queryLimitPerMonth(UserSubscriptionPlan.PlanType.FREE.getQueryLimit())
                .build();
    }

    private void allowQuota() {
        Mockito.when(usageTrackingService.canUserQuery(Mockito.eq(USER_ID), Mockito.any(), Mockito.any()))
                .thenReturn(true);
    }

    private void exhaustQuota() {
        Mockito.when(usageTrackingService.canUserQuery(Mockito.eq(USER_ID), Mockito.any(), Mockito.any()))
                .thenReturn(false);
    }

    private void emptyMarketData() {
        Mockito.when(analyticsQueryPort.findSoldOffers(Mockito.any())).thenReturn(List.of());
        Mockito.when(analyticsQueryPort.findActiveOffers(Mockito.any())).thenReturn(List.of());
    }

    @Test
    void recordsUsageOnceTheQuerySucceeds() {
        allowQuota();
        emptyMarketData();

        service(false).getModelAnalytics(USER_ID, query, freePlan());

        Mockito.verify(usageTrackingService).trackQuery(USER_ID, query);
    }

    @Test
    void doesNotRecordUsageWhenTheQueryFails() {
        allowQuota();
        Mockito.when(analyticsQueryPort.findSoldOffers(Mockito.any()))
                .thenThrow(new IllegalStateException("db down"));

        assertThrows(RuntimeException.class,
                () -> service(false).getModelAnalytics(USER_ID, query, freePlan()));

        Mockito.verify(usageTrackingService, Mockito.never()).trackQuery(Mockito.any(), Mockito.any());
    }

    @Test
    void trackingFailureDoesNotBreakTheResponse() {
        allowQuota();
        emptyMarketData();
        Mockito.doThrow(new IllegalStateException("tracking table locked"))
                .when(usageTrackingService).trackQuery(Mockito.any(), Mockito.any());

        assertNotNull(service(false).getModelAnalytics(USER_ID, query, freePlan()));
    }

    @Test
    void servesTheQueryOverQuotaWhileEnforcementIsOff() {
        exhaustQuota();
        emptyMarketData();

        assertNotNull(service(false).getModelAnalytics(USER_ID, query, freePlan()));
        // still metered — the whole point of running unenforced is seeing the demand
        Mockito.verify(usageTrackingService).trackQuery(USER_ID, query);
    }

    @Test
    void blocksTheQueryOverQuotaOnceEnforcementIsOn() {
        exhaustQuota();

        assertThrows(UsageLimitExceededException.class,
                () -> service(true).getModelAnalytics(USER_ID, query, freePlan()));

        Mockito.verify(usageTrackingService, Mockito.never()).trackQuery(Mockito.any(), Mockito.any());
        Mockito.verifyNoInteractions(analyticsQueryPort);
    }
}
