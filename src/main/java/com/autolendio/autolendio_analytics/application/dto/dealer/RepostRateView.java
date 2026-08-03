package com.autolendio.autolendio_analytics.application.dto.dealer;

/**
 * How much of the sold-side sample is suspected delete-and-repost churn rather than real sales.
 *
 * <p>{@code specMatchedPct} is the upper bound: spec+price similarity also catches a genuinely
 * similar car. {@code dealerMatchedPct} is the lower bound: the same conditions plus the same
 * storefront, observable only where dealer identity was parsed. The second is a strict subset of
 * the first, so the real rate lies between them. Report both; never sum them.
 */
public record RepostRateView(
        int windowDays,
        long soldRows,
        long specMatched,
        long dealerMatched,
        int specMatchedPct,
        int dealerMatchedPct
) {}
