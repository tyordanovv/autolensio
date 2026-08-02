package com.autolendio.autolendio_analytics.domain.port.out.admin;

import com.autolendio.autolendio_analytics.domain.model.admin.BestSellerCampaign;

public interface BestSellerCampaignCommandPort {
    void save(BestSellerCampaign campaign);

    void deleteById(String id);
}
