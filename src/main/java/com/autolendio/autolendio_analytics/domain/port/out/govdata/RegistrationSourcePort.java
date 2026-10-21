package com.autolendio.autolendio_analytics.domain.port.out.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.SourceDataset;

import java.util.List;

/** МВР's vehicle-registration datasets on data.egov.bg. */
public interface RegistrationSourcePort {

    /** Every "Регистрирани ППС" dataset МВР has published, with its resources. Order is not guaranteed. */
    List<SourceDataset> listRegistrationDatasets();

    /** One resource as rows of cells, header row first, exactly as published (strings, nulls allowed). */
    List<List<String>> fetchTable(String resourceUri);
}
