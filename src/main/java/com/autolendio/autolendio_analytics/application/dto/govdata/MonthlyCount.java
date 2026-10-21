package com.autolendio.autolendio_analytics.application.dto.govdata;

import com.autolendio.autolendio_analytics.domain.model.govdata.VehicleCondition;

import java.time.LocalDate;

public record MonthlyCount(LocalDate month, VehicleCondition condition, long registrations) {
}
