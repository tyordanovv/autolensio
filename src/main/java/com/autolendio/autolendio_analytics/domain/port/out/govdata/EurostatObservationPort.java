package com.autolendio.autolendio_analytics.domain.port.out.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.EurostatObservation;

import java.util.List;

public interface EurostatObservationPort {

    /** Replaces every stored observation of the dataset in one transaction. */
    void replaceDataset(String dataset, List<EurostatObservation> observations);

    List<EurostatObservation> findByDataset(String dataset);
}
