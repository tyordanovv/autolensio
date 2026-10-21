package com.autolendio.autolendio_analytics.domain.model.govdata;

import java.time.Instant;

/**
 * One raw МВР make/model string and the catalog car model it stands for, if any.
 * {@code make}/{@code model} are null exactly when {@code status} has no target.
 */
public record ModelAlias(
        String makeRaw,
        String modelRaw,
        String make,
        String model,
        AliasStatus status,
        String method,
        double confidence,
        String reviewedBy,
        Instant reviewedAt
) {

    public static ModelAlias suggested(String makeRaw, String modelRaw, String make, String model,
                                       String method, double confidence) {
        return new ModelAlias(makeRaw, modelRaw, make, model, AliasStatus.SUGGESTED, method, confidence, null, null);
    }

    public static ModelAlias unmatched(String makeRaw, String modelRaw) {
        return new ModelAlias(makeRaw, modelRaw, null, null, AliasStatus.UNMATCHED, "NONE", 0, null, null);
    }

    public ModelAlias confirmedAs(String targetMake, String targetModel, String adminId, Instant at) {
        return new ModelAlias(makeRaw, modelRaw, targetMake, targetModel, AliasStatus.CONFIRMED,
                sameTarget(targetMake, targetModel) ? method : "MANUAL", 1.0, adminId, at);
    }

    public ModelAlias rejected(String adminId, Instant at) {
        return new ModelAlias(makeRaw, modelRaw, null, null, AliasStatus.REJECTED, method, 0, adminId, at);
    }

    private boolean sameTarget(String targetMake, String targetModel) {
        return targetMake.equalsIgnoreCase(String.valueOf(make)) && targetModel.equalsIgnoreCase(String.valueOf(model));
    }
}
