package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.lifecycleemail;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.LifecycleEmailEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.LifecycleEmailJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.system.EmailCategory;
import com.autolendio.autolendio_analytics.domain.model.system.LifecycleEmail;
import com.autolendio.autolendio_analytics.domain.port.out.system.LifecycleEmailLogPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class LifecycleEmailPersistenceAdapter implements LifecycleEmailLogPort {

    private final LifecycleEmailJpaRepository repository;

    @Override
    public Optional<Instant> findSentAt(String userId, LifecycleEmail.Type type, String dedupeKey) {
        return repository.findByUserIdAndEmailTypeAndDedupeKey(userId, type, dedupeKey)
                .map(LifecycleEmailEntity::getSentAt);
    }

    @Override
    public boolean existsForUser(String userId, LifecycleEmail.Type type) {
        return repository.existsByUserIdAndEmailType(userId, type);
    }

    @Override
    public long countSince(String userId, EmailCategory category, Instant since) {
        return repository.countByUserIdAndCategoryAndSentAtAfter(userId, category, since);
    }

    @Override
    @Transactional
    public void save(LifecycleEmail email) {
        LifecycleEmailEntity entity = new LifecycleEmailEntity();
        entity.setId(email.getId());
        entity.setUserId(email.getUserId());
        entity.setEmailType(email.getEmailType());
        entity.setDedupeKey(email.getDedupeKey());
        entity.setCategory(email.getCategory());
        entity.setTrackingToken(email.getTrackingToken());
        entity.setSentAt(email.getSentAt());
        repository.save(entity);
    }

    @Override
    @Transactional
    public boolean markOpened(String trackingToken, Instant openedAt) {
        return repository.findByTrackingToken(trackingToken).map(entity -> {
            if (entity.getOpenedAt() == null) {
                entity.setOpenedAt(openedAt);
                repository.save(entity);
            }
            return true;
        }).orElse(false);
    }

    @Override
    @Transactional
    public boolean markClicked(String trackingToken, Instant clickedAt) {
        return repository.findByTrackingToken(trackingToken).map(entity -> {
            if (entity.getClickedAt() == null) {
                entity.setClickedAt(clickedAt);
                // A click proves an open even when the pixel was blocked.
                if (entity.getOpenedAt() == null) {
                    entity.setOpenedAt(clickedAt);
                }
                repository.save(entity);
            }
            return true;
        }).orElse(false);
    }
}
