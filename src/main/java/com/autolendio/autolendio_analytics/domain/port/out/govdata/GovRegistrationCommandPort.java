package com.autolendio.autolendio_analytics.domain.port.out.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.RegistrationFlow;
import com.autolendio.autolendio_analytics.application.dto.govdata.SnapshotRecord;
import com.autolendio.autolendio_analytics.domain.model.govdata.RegistrationMeasure;

import java.time.YearMonth;
import java.util.Collection;
import java.util.Set;

public interface GovRegistrationCommandPort {

    /**
     * Atomically records an ingested snapshot and replaces that month's flows for {@code measures}: any
     * existing rows for the month and those measures are deleted first, so re-ingesting is idempotent.
     */
    SnapshotRecord saveIngestedSnapshot(SnapshotRecord snapshot, YearMonth month, int monthsCovered,
                                        Set<RegistrationMeasure> measures, Collection<RegistrationFlow> flows);

    /** Records a dataset that was skipped or failed, without touching any flows. */
    void saveSnapshotOutcome(SnapshotRecord snapshot);
}
