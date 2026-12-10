package com.autolendio.autolendio_analytics.application.dto.govdata;

import com.autolendio.autolendio_analytics.domain.model.govdata.VehicleCondition;

public record DimensionCount(String dimension, VehicleCondition condition, long registrations) {
}
