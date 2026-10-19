package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.car.StartDealerImportRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car.DealerImportStatusResponse;
import com.autolendio.autolendio_analytics.domain.port.in.car.DealerOfferImportUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
    private final DealerOfferImportUseCase dealerOfferImportUseCase;

    /**
     * Runs a storefront import on a dealer's behalf: the follow-through for "send me your link and
     * I'll connect it" (the personal onboarding nudge). Same import as the dealer's own button, so
     * the dealer gets the same "your cars are in the garage" email when it finishes.
     */
    @PostMapping("/{userId}/storefront-import")
    public ResponseEntity<DealerImportStatusResponse> startImportForDealer(
            @PathVariable String userId,
            @Valid @RequestBody StartDealerImportRequest request
    ) {
        log.info("Admin starting storefront import for dealer {}: {}", userId, request.storefrontUrl());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(
                DealerImportStatusResponse.from(dealerOfferImportUseCase.startImport(userId, request.storefrontUrl())));
    }

    @GetMapping("/{userId}/storefront-import")
    public ResponseEntity<DealerImportStatusResponse> importStatusForDealer(@PathVariable String userId) {
        return ResponseEntity.ok(DealerImportStatusResponse.from(dealerOfferImportUseCase.getImportStatus(userId)));
    }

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
