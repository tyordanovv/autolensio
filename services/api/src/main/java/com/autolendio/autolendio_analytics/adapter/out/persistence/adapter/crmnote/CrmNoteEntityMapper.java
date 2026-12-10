package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.crmnote;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserCrmNoteEntity;
import com.autolendio.autolendio_analytics.domain.model.admin.CrmNote;

final class CrmNoteEntityMapper {

    private CrmNoteEntityMapper() {}

    static CrmNote toDomain(UserCrmNoteEntity entity) {
        return CrmNote.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .authorUserId(entity.getAuthorUserId())
                .note(entity.getNote())
                .contactedOn(entity.getContactedOn())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    static UserCrmNoteEntity toEntity(CrmNote domain) {
        return UserCrmNoteEntity.builder()
                .id(domain.getId())
                .userId(domain.getUserId())
                .authorUserId(domain.getAuthorUserId())
                .note(domain.getNote())
                .contactedOn(domain.getContactedOn())
                .createdAt(domain.getCreatedAt())
                .updatedAt(domain.getUpdatedAt())
                .build();
    }
}
