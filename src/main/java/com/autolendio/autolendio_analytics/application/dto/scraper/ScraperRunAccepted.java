package com.autolendio.autolendio_analytics.application.dto.scraper;

import java.util.List;

/**
 * What the scraper tells us when it accepts a manual run (its {@code 202}).
 *
 * <p>The run itself happens in the background — this is only the acknowledgement that the selection
 * resolved and the lock was taken. {@code runId} correlates an admin action with a run in the
 * scraper's logs; it is not a handle you can query on its own (there is only one run's state).
 */
public record ScraperRunAccepted(
        String runId,
        int endpoints,
        List<String> targets
) {}
