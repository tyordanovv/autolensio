package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.application.dto.dashboard.DashboardRowView;
import com.autolendio.autolendio_analytics.application.service.analytics.DashboardQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardQueryService dashboardQueryService;

    /**
     * Single dashboard endpoint. Replaces /sold-performance, /activity-90d and
     * /price-distribution — all dashboard lists are client-side sorts/filters of
     * this response (see CHANGES.md).
     */
    @GetMapping("/overview")
    public List<DashboardRowView> overview() {
        return dashboardQueryService.getOverview();
    }
}
