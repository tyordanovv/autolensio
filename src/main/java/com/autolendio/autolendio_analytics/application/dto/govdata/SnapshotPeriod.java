package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.time.LocalDate;
import java.time.YearMonth;

/** The registration period a snapshot's flow tables cover; for МВР this is year-to-date, from 1 January. */
public record SnapshotPeriod(LocalDate from, LocalDate to) {

    public YearMonth lastMonth() {
        return YearMonth.from(to);
    }

    /** True for a January snapshot, whose year-to-date figures already are the month's flow. */
    public boolean coversSingleMonth() {
        return YearMonth.from(from).equals(YearMonth.from(to));
    }
}
