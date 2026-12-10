package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.time.LocalDate;
import java.util.List;

/** Supply cover for every catalog model in the latest run, for the dashboard chip and the model page. */
public record MarketDepthView(LocalDate asOf, LocalDate importsTo, List<ModelSignalView> models, String source) {
}
