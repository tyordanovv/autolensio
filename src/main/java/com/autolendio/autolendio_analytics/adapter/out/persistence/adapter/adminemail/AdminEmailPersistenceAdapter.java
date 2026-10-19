package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.adminemail;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.AdminEmailRecipientEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.AdminEmailJpaRepository;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.AdminEmailRecipientJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmail;
import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmailRecipient;
import com.autolendio.autolendio_analytics.domain.port.out.admin.AdminEmailCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.AdminEmailQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Component
@RequiredArgsConstructor
public class AdminEmailPersistenceAdapter implements AdminEmailCommandPort, AdminEmailQueryPort {

    private final AdminEmailJpaRepository emailRepository;
    private final AdminEmailRecipientJpaRepository recipientRepository;

    @Override
    @Transactional
    public void saveEmailWithRecipients(AdminEmail email, List<AdminEmailRecipient> recipients) {
        emailRepository.save(AdminEmailEntityMapper.toEntity(email));
        recipientRepository.saveAll(recipients.stream()
                .map(AdminEmailEntityMapper::toEntity)
                .toList());
    }

    @Override
    @Transactional
    public void markRecipientSent(String recipientId, Instant sentAt) {
        recipientRepository.findById(recipientId).ifPresent(entity -> {
            entity.setStatus(AdminEmailRecipient.DeliveryStatus.SENT);
            entity.setSentAt(sentAt);
            entity.setErrorMessage(null);
            recipientRepository.save(entity);
        });
    }

    @Override
    @Transactional
    public void markRecipientFailed(String recipientId, Instant attemptedAt, String errorMessage) {
        recipientRepository.findById(recipientId).ifPresent(entity -> {
            entity.setStatus(AdminEmailRecipient.DeliveryStatus.FAILED);
            entity.setSentAt(attemptedAt);
            entity.setErrorMessage(errorMessage);
            recipientRepository.save(entity);
        });
    }

    @Override
    @Transactional
    public void markOpenedIfFirst(String trackingToken, Instant openedAt) {
        recipientRepository.findByTrackingToken(trackingToken).ifPresent(entity -> {
            if (entity.getOpenedAt() == null) {
                entity.setOpenedAt(openedAt);
                recipientRepository.save(entity);
            }
        });
    }

    @Override
    @Transactional
    public void markClickedIfFirst(String trackingToken, Instant clickedAt) {
        recipientRepository.findByTrackingToken(trackingToken).ifPresent(entity -> {
            if (entity.getClickedAt() == null) {
                entity.setClickedAt(clickedAt);
                if (entity.getOpenedAt() == null) {
                    entity.setOpenedAt(clickedAt);
                }
                recipientRepository.save(entity);
            }
        });
    }

    @Override
    public List<AdminEmail> findAllOrderByCreatedAtDesc() {
        return emailRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(AdminEmailEntityMapper::toDomain)
                .toList();
    }

    @Override
    public List<AdminEmailRecipient> findRecipientsByEmailIds(Collection<String> emailIds) {
        return toDomainList(recipientRepository.findByAdminEmailIdIn(emailIds));
    }

    @Override
    public List<AdminEmailRecipient> findPendingRecipients(String emailId) {
        return toDomainList(recipientRepository.findByAdminEmailIdAndStatus(
                emailId, AdminEmailRecipient.DeliveryStatus.PENDING));
    }

    private static List<AdminEmailRecipient> toDomainList(List<AdminEmailRecipientEntity> entities) {
        return entities.stream()
                .map(AdminEmailEntityMapper::toDomain)
                .toList();
    }
}
