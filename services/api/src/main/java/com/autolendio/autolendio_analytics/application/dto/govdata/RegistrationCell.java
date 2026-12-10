package com.autolendio.autolendio_analytics.application.dto.govdata;

import com.autolendio.autolendio_analytics.domain.model.govdata.RegistrationMeasure;
import com.autolendio.autolendio_analytics.domain.model.govdata.VehicleCondition;

/**
 * The key of one count in an МВР table. Empty strings rather than nulls for absent parts, matching the
 * NOT NULL DEFAULT '' columns, so two cells compare equal exactly when they hit the same primary key.
 */
public record RegistrationCell(
        RegistrationMeasure measure,
        String makeRaw,
        String modelRaw,
        VehicleCondition condition,
        String dimension
) {
}
