package com.autolendio.autolendio_analytics.domain.port.out.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.EurostatObservation;

import java.util.List;
import java.util.Map;

/** Eurostat's dissemination API (JSON-stat). */
public interface EurostatSourcePort {

    /** Every observation of {@code dataset} matching the filters (dimension code to allowed values). */
    List<EurostatObservation> fetch(String dataset, Map<String, List<String>> filters);
}
