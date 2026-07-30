package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.EmailCampaignEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EmailCampaignJpaRepository extends JpaRepository<EmailCampaignEntity, String> {
    Optional<EmailCampaignEntity> findByPeriod(String period);

    List<EmailCampaignEntity> findAllByOrderByPeriodDesc();
}
