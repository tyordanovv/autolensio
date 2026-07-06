package com.autolendio.autolendio_analytics.application.dto.dashboard;

import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;

/**
 * One dashboard row per (make, model, generation). Every dashboard list — fastest
 * sellers, inventory traps, volume leaders, price overview — is a client-side
 * sort/filter of this single response (see CHANGES.md).
 */
public record DashboardRowView(
        String make,
        String model,
        String computedGeneration,
        ConfigStatsView stats,
        boolean inventoryTrap
) {}
