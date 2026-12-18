package com.autolendio.autolendio_analytics.domain.port.in.admin;

/** The team chat's numbers: how many signed up, came back, searched, posted loads and asked for contacts. */
public interface TeamStatsUseCase {

    /** Last Monday to Sunday against the week before, posted every Monday morning. */
    void sendWeeklyStats();

    /** The last seven days up to now against the seven before, as the reply to {@code /stats}. */
    String recentStats();
}
