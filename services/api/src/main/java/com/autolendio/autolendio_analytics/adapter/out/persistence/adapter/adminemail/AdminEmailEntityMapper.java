package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.adminemail;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.AdminEmailEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.AdminEmailRecipientEntity;
import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmail;
import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmailRecipient;

final class AdminEmailEntityMapper {

    private AdminEmailEntityMapper() {}

    static AdminEmail toDomain(AdminEmailEntity entity) {
        return AdminEmail.builder()
                .id(entity.getId())
                .subject(entity.getSubject())
                .bodyHtml(entity.getBodyHtml())
                .sentByUserId(entity.getSentBy())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    static AdminEmailEntity toEntity(AdminEmail domain) {
        AdminEmailEntity entity = new AdminEmailEntity();
        entity.setId(domain.getId());
        entity.setSubject(domain.getSubject());
        entity.setBodyHtml(domain.getBodyHtml());
        entity.setSentBy(domain.getSentByUserId());
        return entity;
    }

    static AdminEmailRecipient toDomain(AdminEmailRecipientEntity entity) {
        return AdminEmailRecipient.builder()
                .id(entity.getId())
                .adminEmailId(entity.getAdminEmailId())
                .userId(entity.getUserId())
                .recipientEmail(entity.getRecipientEmail())
                .status(entity.getStatus())
                .errorMessage(entity.getErrorMessage())
                .trackingToken(entity.getTrackingToken())
                .sentAt(entity.getSentAt())
                .openedAt(entity.getOpenedAt())
                .build();
    }

    static AdminEmailRecipientEntity toEntity(AdminEmailRecipient domain) {
        AdminEmailRecipientEntity entity = new AdminEmailRecipientEntity();
        entity.setId(domain.getId());
        entity.setAdminEmailId(domain.getAdminEmailId());
        entity.setUserId(domain.getUserId());
        entity.setRecipientEmail(domain.getRecipientEmail());
        entity.setStatus(domain.getStatus());
        entity.setErrorMessage(domain.getErrorMessage());
        entity.setTrackingToken(domain.getTrackingToken());
        entity.setSentAt(domain.getSentAt());
        entity.setOpenedAt(domain.getOpenedAt());
        return entity;
    }
}
