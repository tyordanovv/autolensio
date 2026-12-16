package com.autolendio.autolendio_analytics.domain.port.in.admin;

/**
 * The team's morning digest in the Telegram channel: yesterday's registrations and the new accounts nobody has
 * contacted yet. Posts nothing on a day with neither.
 */
public interface SendTeamDigestUseCase {
    void sendDailyDigest();
}
