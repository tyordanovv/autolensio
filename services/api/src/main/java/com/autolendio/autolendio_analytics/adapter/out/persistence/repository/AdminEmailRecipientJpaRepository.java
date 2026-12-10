package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.AdminEmailRecipientEntity;
import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmailRecipient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AdminEmailRecipientJpaRepository extends JpaRepository<AdminEmailRecipientEntity, String> {
    List<AdminEmailRecipientEntity> findByAdminEmailIdIn(Collection<String> adminEmailIds);

    List<AdminEmailRecipientEntity> findByAdminEmailIdAndStatus(
            String adminEmailId, AdminEmailRecipient.DeliveryStatus status);

    Optional<AdminEmailRecipientEntity> findByTrackingToken(String trackingToken);
}
