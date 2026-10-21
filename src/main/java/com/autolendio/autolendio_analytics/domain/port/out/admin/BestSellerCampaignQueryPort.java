package com.autolendio.autolendio_analytics.domain.port.out.admin;

import com.autolendio.autolendio_analytics.domain.model.admin.BestSellerCampaign;
import com.autolendio.autolendio_analytics.domain.model.admin.CampaignKind;

import java.util.List;
import java.util.Optional;

public interface BestSellerCampaignQueryPort {
    Optional<BestSellerCampaign> findById(String id);

    Optional<BestSellerCampaign> findByKindAndPeriod(CampaignKind kind, String period);

    List<BestSellerCampaign> findAllOrderByPeriodDesc();
}
