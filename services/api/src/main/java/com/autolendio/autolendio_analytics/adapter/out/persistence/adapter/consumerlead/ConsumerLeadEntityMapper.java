package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.consumerlead;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.ConsumerLeadEntity;
import com.autolendio.autolendio_analytics.domain.model.consumer.ConsumerLead;

final class ConsumerLeadEntityMapper {

    private ConsumerLeadEntityMapper() {}

    static ConsumerLeadEntity toEntity(ConsumerLead lead) {
        ConsumerLeadEntity entity = new ConsumerLeadEntity();
        entity.setEmail(lead.getEmail());
        entity.setIntent(lead.getIntent());
        entity.setPhone(lead.getPhone());
        entity.setMake(lead.getMake());
        entity.setModel(lead.getModel());
        entity.setGeneration(lead.getGeneration());
        entity.setFuel(lead.getFuel());
        entity.setAllWheelDrive(lead.getAllWheelDrive());
        entity.setYear(lead.getYear());
        entity.setKm(lead.getKm());
        entity.setPs(lead.getPs());
        entity.setRequestCount(lead.getRequestCount());
        entity.setCreatedAt(lead.getCreatedAt());
        entity.setLastRequestedAt(lead.getLastRequestedAt());
        return entity;
    }

    static ConsumerLead toDomain(ConsumerLeadEntity entity) {
        return ConsumerLead.builder()
                .email(entity.getEmail())
                .intent(entity.getIntent())
                .phone(entity.getPhone())
                .make(entity.getMake())
                .model(entity.getModel())
                .generation(entity.getGeneration())
                .fuel(entity.getFuel())
                .allWheelDrive(entity.getAllWheelDrive())
                .year(entity.getYear())
                .km(entity.getKm())
                .ps(entity.getPs())
                .requestCount(entity.getRequestCount())
                .createdAt(entity.getCreatedAt())
                .lastRequestedAt(entity.getLastRequestedAt())
                .build();
    }
}
