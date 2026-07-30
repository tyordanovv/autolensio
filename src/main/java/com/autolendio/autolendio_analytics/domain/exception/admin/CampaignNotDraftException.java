package com.autolendio.autolendio_analytics.domain.exception.admin;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

/**
 * A campaign can only be regenerated, edited, or sent while it is still a DRAFT.
 * Once sent it is a permanent record of what actually went out, so it becomes immutable.
 */
public class CampaignNotDraftException extends DomainException {

    public CampaignNotDraftException(String campaignId) {
        super("Campaign " + campaignId + " has already been sent and can no longer be changed");
    }
}
