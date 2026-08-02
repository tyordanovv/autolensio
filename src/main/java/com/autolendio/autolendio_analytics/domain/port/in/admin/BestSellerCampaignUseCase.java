package com.autolendio.autolendio_analytics.domain.port.in.admin;

import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailResult;
import com.autolendio.autolendio_analytics.application.dto.bestseller.SendCampaignCommand;
import com.autolendio.autolendio_analytics.domain.model.admin.BestSellerCampaign;

import java.util.List;

public interface BestSellerCampaignUseCase {

    /**
     * Generates the DRAFT for the month that just ended, if one doesn't already exist for
     * that period. A no-op when a campaign (DRAFT or SENT) for the period is already there,
     * so the nightly/monthly job never clobbers in-progress admin edits or re-sends.
     */
    BestSellerCampaign generateForCurrentMonth();

    /** Re-runs the ranking query and re-renders the HTML for an existing DRAFT campaign. */
    BestSellerCampaign regenerate(String campaignId);

    /** Hand-edits a DRAFT campaign's subject/HTML directly. */
    BestSellerCampaign updateContent(String campaignId, String subject, String bodyHtml);

    BestSellerCampaign getById(String campaignId);

    List<BestSellerCampaign> list();

    /** Sends a DRAFT campaign via the existing admin-email pipeline and marks it SENT. */
    SendAdminEmailResult send(String campaignId, SendCampaignCommand command);

    /** Deletes a DRAFT campaign. SENT campaigns are a permanent record and cannot be deleted. */
    void delete(String campaignId);
}
