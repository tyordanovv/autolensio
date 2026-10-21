package com.autolendio.autolendio_analytics.domain.model.admin;

import com.autolendio.autolendio_analytics.domain.exception.admin.CampaignNotDraftException;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

/**
 * One row per calendar month per {@link CampaignKind}: the "market movers" email, or
 * "Пазарни сигнали". DRAFT content can be regenerated or hand-edited any number of times;
 * sending freezes it as SENT so the record matches what recipients actually received.
 */
@Getter
@Builder(toBuilder = true)
public class BestSellerCampaign {
    private final String id;
    private final CampaignKind kind;
    private final String period;
    private final String subject;
    private final String bodyHtml;
    private final CampaignStatus status;
    private final Instant generatedAt;
    private final Instant updatedAt;
    private final Instant sentAt;
    private final String sentAdminEmailId;

    public static BestSellerCampaign create(String period, String subject, String bodyHtml) {
        return create(CampaignKind.MARKET_MOVERS, period, subject, bodyHtml);
    }

    public static BestSellerCampaign create(CampaignKind kind, String period, String subject, String bodyHtml) {
        Instant now = Instant.now();
        return BestSellerCampaign.builder()
                .id(UUID.randomUUID().toString())
                .kind(kind)
                .period(period)
                .subject(subject)
                .bodyHtml(bodyHtml)
                .status(CampaignStatus.DRAFT)
                .generatedAt(now)
                .updatedAt(now)
                .build();
    }

    public BestSellerCampaign withContent(String subject, String bodyHtml) {
        requireDraft();
        return toBuilder()
                .subject(subject)
                .bodyHtml(bodyHtml)
                .updatedAt(Instant.now())
                .build();
    }

    /** Throws {@link CampaignNotDraftException} unless still DRAFT — check before an external
     *  side effect (the actual send) that {@link #markSent} alone can't guard retroactively. */
    public void assertDraft() {
        requireDraft();
    }

    public BestSellerCampaign markSent(String sentAdminEmailId) {
        requireDraft();
        Instant now = Instant.now();
        return toBuilder()
                .status(CampaignStatus.SENT)
                .sentAdminEmailId(sentAdminEmailId)
                .sentAt(now)
                .updatedAt(now)
                .build();
    }

    private void requireDraft() {
        if (status != CampaignStatus.DRAFT) {
            throw new CampaignNotDraftException(id);
        }
    }
}
