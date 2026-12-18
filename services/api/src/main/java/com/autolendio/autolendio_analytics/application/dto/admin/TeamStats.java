package com.autolendio.autolendio_analytics.application.dto.admin;

/**
 * What happened in one period, for the team chat. Admin accounts are left out of every user-side count.
 *
 * <p>{@code dealersActive}/{@code carriersActive} read {@code users.last_seen_at}, which only keeps the latest
 * visit: they count everyone seen since the period began, up to now, and cannot be computed for a past period.
 */
public record TeamStats(
        long dealersRegistered,
        long carriersRegistered,
        long registeredVerified,
        long dealersActive,
        long carriersActive,
        long contacted,
        long analyticsQueries,
        long analyticsUsers,
        long garageCarsAdded,
        long loadsPosted,
        long loadCarsPosted,
        long loadsClosed,
        long tripsPosted,
        long carrierRevealsOfDealers,
        long dealerRevealsOfCarriers,
        long consumerSellLeads,
        long consumerBuyLeads
) {
    public long registered() {
        return dealersRegistered + carriersRegistered;
    }
}
