package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.DealerAnalyticsDetailResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.DealerAnalyticsSummaryResponse;
import com.autolendio.autolendio_analytics.domain.port.in.admin.DealerAnalyticsAdminUseCase;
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
