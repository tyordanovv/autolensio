package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.analytics.ConfigurationResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car.DealerIdentityResponse;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerAnalyticsDetailView;

import java.util.List;

public record DealerAnalyticsDetailResponse(
        DealerIdentityResponse dealer,
        List<ConfigurationResponse> savedConfigurations,
        List<DealerSearchResponse> searches
) {
    public static DealerAnalyticsDetailResponse from(DealerAnalyticsDetailView view) {
        return new DealerAnalyticsDetailResponse(
                DealerIdentityResponse.from(view.dealer()),
                view.savedConfigurations().stream().map(ConfigurationResponse::from).toList(),
                view.searches().stream().map(DealerSearchResponse::from).toList()
        );
    }
}
