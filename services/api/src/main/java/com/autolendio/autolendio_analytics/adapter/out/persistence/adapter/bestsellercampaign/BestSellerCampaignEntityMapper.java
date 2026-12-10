package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.bestsellercampaign;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.EmailCampaignEntity;
import com.autolendio.autolendio_analytics.domain.model.admin.BestSellerCampaign;

final class BestSellerCampaignEntityMapper {

    private BestSellerCampaignEntityMapper() {}

    static BestSellerCampaign toDomain(EmailCampaignEntity entity) {
        return BestSellerCampaign.builder()
                .id(entity.getId())
                .kind(entity.getKind())
                .period(entity.getPeriod())
                .subject(entity.getSubject())
                .bodyHtml(entity.getBodyHtml())
                .status(entity.getStatus())
                .generatedAt(entity.getGeneratedAt())
                .updatedAt(entity.getUpdatedAt())
                .sentAt(entity.getSentAt())
                .sentAdminEmailId(entity.getSentAdminEmailId())
                .build();
    }

    static EmailCampaignEntity toEntity(BestSellerCampaign domain) {
        EmailCampaignEntity entity = new EmailCampaignEntity();
        entity.setId(domain.getId());
        entity.setKind(domain.getKind());
        entity.setPeriod(domain.getPeriod());
        entity.setSubject(domain.getSubject());
        entity.setBodyHtml(domain.getBodyHtml());
        entity.setStatus(domain.getStatus());
        entity.setGeneratedAt(domain.getGeneratedAt());
        entity.setUpdatedAt(domain.getUpdatedAt());
        entity.setSentAt(domain.getSentAt());
        entity.setSentAdminEmailId(domain.getSentAdminEmailId());
        return entity;
    }
}
