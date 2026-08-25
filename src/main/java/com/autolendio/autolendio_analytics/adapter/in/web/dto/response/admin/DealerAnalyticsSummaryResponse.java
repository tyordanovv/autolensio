package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerAnalyticsSummaryView;

public record DealerAnalyticsSummaryResponse(
        String userId,
        String dealershipName,
        String firstName,
        String lastName,
        String phone,
        boolean active,
        long savedConfigurations,
        long totalSearches
) {
    public static DealerAnalyticsSummaryResponse from(DealerAnalyticsSummaryView view) {
        return new DealerAnalyticsSummaryResponse(
                view.dealer().userId(),
                view.dealer().dealershipName(),
                view.dealer().firstName(),
                view.dealer().lastName(),
                view.dealer().phone(),
                view.dealer().active(),
                view.savedConfigurations(),
                view.totalSearches()
        );
    }
}
