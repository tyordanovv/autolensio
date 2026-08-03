package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.application.dto.dealer.RepostRateView;
import com.autolendio.autolendio_analytics.domain.port.in.admin.DataQualityUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/data-quality")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class DataQualityAdminController {

    private final DataQualityUseCase dataQualityService;

    /**
     * Share of the sold sample that looks like delete-and-repost churn rather than a real sale.
     *
     * <p>A heavy self-join over the sold window with no supporting index — an occasional
     * diagnostic, not something to poll or put behind a dashboard widget.
     */
    @GetMapping("/repost-rate")
    public ResponseEntity<RepostRateView> getRepostRate(
            @RequestParam(defaultValue = "90") int windowDays
    ) {
        log.info("Admin measuring repost rate (windowDays={})", windowDays);

        return ResponseEntity.ok(dataQualityService.repostRate(windowDays));
    }
}
