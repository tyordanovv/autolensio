package com.autolendio.autolendio_analytics.domain.port.out.admin;

import com.autolendio.autolendio_analytics.application.dto.admin.TeamStats;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Collection;

/** Counts for the team chat's stats, over every product at once. */
public interface TeamStatsQueryPort {

    /**
     * What happened in {@code [from, to)}. Accounts whose email is in {@code excludedEmails} (the admins) are left
     * out; CRM contact dates, being calendar days, are read in {@code zone}.
     */
    TeamStats count(Instant from, Instant to, ZoneId zone, Collection<String> excludedEmails);
}
