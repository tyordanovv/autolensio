package com.autolendio.autolendio_analytics.application.service.system;

import com.autolendio.autolendio_analytics.domain.port.in.system.DataRetentionUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.system.DataRetentionPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * How long personal data is kept (GDPR storage limitation), enforced nightly by
 * {@code DataRetentionJob}. Changing a period is a policy change: the privacy policy's retention
 * section ({@code apps/dealer/src/content/legal/privacy.ts}) must say the same.
 * <p>
 * The account deletion runs last, so a failure there (it alerts the team chat, like any failed
 * job) doesn't hold up the others.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DataRetentionService implements DataRetentionUseCase {

    /** An expired token is refused anyway; a week keeps "already verified" answering late clicks. */
    static final int ONE_TIME_TOKEN_DAYS_AFTER_EXPIRY = 7;
    /** Well clear of the verification reminders, which go out at 24 and 72 hours and never past 7 days. */
    static final int UNVERIFIED_ACCOUNT_DAYS = 30;
    static final int ANALYTICS_USAGE_MONTHS = 24;
    static final int CONSUMER_LEAD_MONTHS = 12;
    static final int TRANSPORT_HISTORY_MONTHS = 24;
    /** Every statistic windows on the last 90 days; the census and repost check never look this far back. */
    static final int DEALER_IDENTITY_MONTHS = 24;

    private final DataRetentionPort retention;

    @Override
    public void purgeExpired() {
        int tokens = retention.deleteExpiredOneTimeTokens(ONE_TIME_TOKEN_DAYS_AFTER_EXPIRY);
        int usage = retention.deleteAnalyticsUsage(ANALYTICS_USAGE_MONTHS);
        int leads = retention.deleteConsumerLeads(CONSUMER_LEAD_MONTHS);
        int transport = retention.deleteTransportHistory(TRANSPORT_HISTORY_MONTHS);
        int listings = retention.clearDealerIdentity(DEALER_IDENTITY_MONTHS);
        int accounts = retention.deleteUnverifiedAccounts(UNVERIFIED_ACCOUNT_DAYS);
        log.info("Data retention: deleted {} expired one-time tokens, {} analytics query rows, {} consumer leads, "
                        + "{} transport trips and loads, {} unverified accounts; cleared the dealer from {} old listings",
                tokens, usage, leads, transport, accounts, listings);
    }
}
