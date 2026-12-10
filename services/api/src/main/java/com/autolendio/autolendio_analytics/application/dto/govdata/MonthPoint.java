package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.time.LocalDate;

public record MonthPoint(LocalDate month, long newCount, long usedCount, long otherCount) {
}
