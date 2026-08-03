package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.DealerAnalyticsDetailResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.DealerAnalyticsSummaryResponse;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerMarketCensusView;
import com.autolendio.autolendio_analytics.domain.port.in.admin.DealerAnalyticsAdminUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.admin.DealerMarketCensusUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/admin/dealers")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class DealerAnalyticsAdminController {

    private final DealerAnalyticsAdminUseCase dealerAnalyticsAdminService;
    private final DealerMarketCensusUseCase dealerMarketCensusService;

    /**
     * The dealer market as the scraper sees it, not as our user table sees it: every mobile.bg
     * storefront in {@code car_offers} with its live inventory and 90-day turnover, flagged by
     * whether an account already claims it. Filter to {@code registered = false} for outbound.
     */
    @GetMapping("/market")
    public ResponseEntity<DealerMarketCensusView> getMarketCensus(
            @RequestParam(defaultValue = "100") int limit
    ) {
        log.info("Admin fetching dealer market census (limit={})", limit);

        return ResponseEntity.ok(dealerMarketCensusService.census(limit));
    }

    @GetMapping
    public ResponseEntity<List<DealerAnalyticsSummaryResponse>> listDealers() {
        log.info("Admin listing dealers with analytics counts");

        List<DealerAnalyticsSummaryResponse> dealers = dealerAnalyticsAdminService.listDealers()
                .stream()
                .map(DealerAnalyticsSummaryResponse::from)
                .toList();

        return ResponseEntity.ok(dealers);
    }

    @GetMapping("/{userId}/analytics")
    public ResponseEntity<DealerAnalyticsDetailResponse> getDealerAnalytics(
            @PathVariable String userId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month
    ) {
        log.info("Admin fetching analytics for dealer '{}' (month={})", userId, month);

        return dealerAnalyticsAdminService.getDealerAnalytics(userId, month)
                .map(DealerAnalyticsDetailResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
