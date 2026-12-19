package com.autolendio.autolendio_analytics.domain.port.out.system;

/** The deletes behind the retention rules. Each returns how many rows it deleted or cleared. */
public interface DataRetentionPort {

    /** Password-reset and email-verification tokens that expired more than {@code days} ago, used or not. */
    int deleteExpiredOneTimeTokens(int days);

    /**
     * Accounts that never verified their email, created more than {@code days} ago, that nothing
     * else refers to: no CRM note, campaign, imported listing or transport trip, load or reveal.
     * Their tokens, usage counters, settings and email log go with them.
     */
    int deleteUnverifiedAccounts(int days);

    /** Rows of the analytics query log older than {@code months}. The monthly totals stay. */
    int deleteAnalyticsUsage(int months);

    /** Landing-page leads whose last request is older than {@code months}. */
    int deleteConsumerLeads(int months);

    /**
     * Trips that departed, and loads whose pickup window ended, more than {@code months} ago,
     * with their stops, cars and contact reveals.
     */
    int deleteTransportHistory(int months);

    /**
     * Clears the seller (storefront, name, location) from listings delisted more than
     * {@code months} ago. The listing stays: its price and days on the market are market data.
     */
    int clearDealerIdentity(int months);
}
