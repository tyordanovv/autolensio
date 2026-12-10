package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerAnalyticsDetailView;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerAnalyticsSummaryView;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerIdentity;
import com.autolendio.autolendio_analytics.domain.port.in.admin.DealerAnalyticsAdminUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.AnalyticsConfigurationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.UserAnalyticsUsageQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class DealerAnalyticsAdminService implements DealerAnalyticsAdminUseCase {

    private final UserQueryPort userQueryPort;
    private final AnalyticsConfigurationQueryPort configurationQueryPort;
    private final UserAnalyticsUsageQueryPort usageQueryPort;

    @Override
    public List<DealerAnalyticsSummaryView> listDealers() {
        log.debug("Listing dealers with analytics counts (admin)");

        Map<String, Long> configCounts = configurationQueryPort.countByUser();
        Map<String, Long> searchCounts = usageQueryPort.countSearchesByUser();

        return userQueryPort.findAll().stream()
                .map(user -> {
                    String userId = user.getId().value();
                    return new DealerAnalyticsSummaryView(
                            DealerIdentity.from(user),
                            configCounts.getOrDefault(userId, 0L),
                            searchCounts.getOrDefault(userId, 0L)
                    );
                })
                .toList();
    }

    @Override
    public Optional<DealerAnalyticsDetailView> getDealerAnalytics(String userId, YearMonth month) {
        log.debug("Fetching analytics for dealer '{}' (month={}) (admin)", userId, month);

        return userQueryPort.findById(userId)
                .map(user -> new DealerAnalyticsDetailView(
                        DealerIdentity.from(user),
                        configurationQueryPort.findByUserId(userId),
                        usageQueryPort.findSearchSummaries(userId, month)
                ));
    }
}
