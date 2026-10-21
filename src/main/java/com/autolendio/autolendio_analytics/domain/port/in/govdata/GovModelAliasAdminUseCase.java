package com.autolendio.autolendio_analytics.domain.port.in.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.ConfirmAliasCommand;
import com.autolendio.autolendio_analytics.application.dto.govdata.GovCoverageView;
import com.autolendio.autolendio_analytics.application.dto.govdata.RawModelVolume;
import com.autolendio.autolendio_analytics.domain.model.govdata.AliasStatus;

import java.util.List;

public interface GovModelAliasAdminUseCase {

    /** Raw strings by volume over the last 12 months, optionally filtered by alias status and a search term. */
    List<RawModelVolume> listAliases(AliasStatus status, String query, int page, int size);

    /**
     * Points a raw string at a catalog make/model and marks it CONFIRMED.
     *
     * @throws IllegalArgumentException when the target is not in the car catalog
     */
    void confirm(ConfirmAliasCommand command);

    /** Marks a raw string REJECTED: it counts toward no model and is never auto-suggested again. */
    void reject(String makeRaw, String modelRaw, String adminId);

    /**
     * Suggests aliases for raw strings that have none, and re-runs the suggester over UNMATCHED and
     * auto-SUGGESTED ones (never over CONFIRMED or REJECTED). Returns how many rows changed.
     */
    int resuggest();

    /** Suggests aliases only for raw strings that have no alias row yet. Called after every ingest. */
    int suggestMissing();

    GovCoverageView coverage(int months);
}
