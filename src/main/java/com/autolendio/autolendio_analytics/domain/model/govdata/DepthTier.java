package com.autolendio.autolendio_analytics.domain.model.govdata;

/**
 * Supply cover in bands: up to {@code thin-cover-months} is "Тънко предлагане", above
 * {@code saturated-cover-months} "Наситено", "Нормално" in between. The cut points (4 / 7) are the tiers that
 * separated sell-through on scope-clean models in the 2026-07 research.
 */
public enum DepthTier {
    THIN,
    NORMAL,
    SATURATED
}
