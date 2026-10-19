package com.autolendio.autolendio_analytics.domain.model.car;

/**
 * Published when a dealer's storefront import ends, successfully or not. An event rather than a
 * direct call so the import (car module) doesn't depend on whoever reacts to it — today the
 * lifecycle emails, which tell the dealer their cars are in and alert the team.
 *
 * @param totalListings listings the storefront scan found; 0 on failure
 * @param error         user-facing failure reason; null on success
 */
public record DealerImportFinished(
        String userId,
        String storefrontUrl,
        boolean succeeded,
        int totalListings,
        int reserved,
        boolean incompleteScan,
        String error
) {
}
