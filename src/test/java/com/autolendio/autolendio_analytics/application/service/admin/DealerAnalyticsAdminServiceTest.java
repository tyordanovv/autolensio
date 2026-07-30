package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerAnalyticsDetailView;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerAnalyticsSummaryView;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerSearchSummary;
import com.autolendio.autolendio_analytics.domain.model.analytics.AnalyticsConfiguration;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.AnalyticsConfigurationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.UserAnalyticsUsageQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DealerAnalyticsAdminServiceTest {

    @Mock private UserQueryPort userQueryPort;
    @Mock private AnalyticsConfigurationQueryPort configurationQueryPort;
    @Mock private UserAnalyticsUsageQueryPort usageQueryPort;

    @InjectMocks private DealerAnalyticsAdminService service;

    private static User user(String id, String dealershipName, boolean active) {
        return User.builder()
                .id(new User.UserId(id))
                .email(new User.Email("dealer@example.com"))
                .firstName("Anna")
                .lastName("Keller")
                .dealershipName(dealershipName)
                .isActive(active)
                .build();
    }

    @Test
    void listDealersReportsAccountActivation() {
        when(userQueryPort.findAll()).thenReturn(List.of(
                user("active-id", "Auto Meister BG", true),
                user("pending-id", null, false)));
        when(configurationQueryPort.countByUser()).thenReturn(Map.of());
        when(usageQueryPort.countSearchesByUser()).thenReturn(Map.of());

        List<DealerAnalyticsSummaryView> dealers = service.listDealers();

        assertTrue(dealers.get(0).dealer().active());
        assertFalse(dealers.get(1).dealer().active());
    }

    @Test
    void listDealersAttachesCountsPerDealer() {
        when(userQueryPort.findAll()).thenReturn(List.of(user("u1", "Auto Meister BG", true)));
        when(configurationQueryPort.countByUser()).thenReturn(Map.of("u1", 4L));
        when(usageQueryPort.countSearchesByUser()).thenReturn(Map.of("u1", 87L));

        DealerAnalyticsSummaryView view = service.listDealers().get(0);

        assertEquals("u1", view.dealer().userId());
        assertEquals("Auto Meister BG", view.dealer().dealershipName());
        assertEquals(4L, view.savedConfigurations());
        assertEquals(87L, view.totalSearches());
    }

    @Test
    void listDealersDefaultsMissingCountsToZero() {
        when(userQueryPort.findAll()).thenReturn(List.of(user("no-activity", null, true)));
        when(configurationQueryPort.countByUser()).thenReturn(Map.of("someone-else", 3L));
        when(usageQueryPort.countSearchesByUser()).thenReturn(Map.of("someone-else", 9L));

        DealerAnalyticsSummaryView view = service.listDealers().get(0);

        assertEquals(0L, view.savedConfigurations());
        assertEquals(0L, view.totalSearches());
    }

    @Test
    void getDealerAnalyticsReturnsSavedConfigurationsAndSearches() {
        AnalyticsConfiguration config = AnalyticsConfiguration.builder()
                .id(1L).userId("u1").configurationName("BMW 320d F30").build();
        DealerSearchSummary search =
                new DealerSearchSummary("BMW", "320d", "F30", 2L, Instant.parse("2026-07-15T10:00:00Z"));

        when(userQueryPort.findById("u1")).thenReturn(Optional.of(user("u1", "Auto Meister BG", true)));
        when(configurationQueryPort.findByUserId("u1")).thenReturn(List.of(config));
        when(usageQueryPort.findSearchSummaries("u1", null)).thenReturn(List.of(search));

        DealerAnalyticsDetailView view = service.getDealerAnalytics("u1", null).orElseThrow();

        assertTrue(view.dealer().active());
        assertEquals(List.of(config), view.savedConfigurations());
        assertEquals(List.of(search), view.searches());
    }

    @Test
    void getDealerAnalyticsPassesMonthThroughToUsagePort() {
        YearMonth month = YearMonth.of(2026, 7);
        when(userQueryPort.findById("u1")).thenReturn(Optional.of(user("u1", null, true)));
        when(configurationQueryPort.findByUserId("u1")).thenReturn(List.of());
        when(usageQueryPort.findSearchSummaries("u1", month)).thenReturn(List.of());

        service.getDealerAnalytics("u1", month);

        verify(usageQueryPort).findSearchSummaries("u1", month);
    }

    @Test
    void getDealerAnalyticsIsEmptyForUnknownUser() {
        when(userQueryPort.findById("nope")).thenReturn(Optional.empty());

        assertTrue(service.getDealerAnalytics("nope", null).isEmpty());
        verify(usageQueryPort, never()).findSearchSummaries(any(), isNull());
    }
}
