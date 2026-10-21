package com.autolendio.autolendio_analytics.domain.port.in.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.MarketOverviewView;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelRegistrationsView;

public interface MarketRegistrationsUseCase {

    /** @param months how many months of history to return, counting back from the latest ingested month */
    ModelRegistrationsView forModel(String make, String model, int months);

    MarketOverviewView overview(int months);
}
