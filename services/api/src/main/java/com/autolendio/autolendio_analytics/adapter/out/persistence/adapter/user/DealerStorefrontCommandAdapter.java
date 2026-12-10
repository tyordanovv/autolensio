package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.user;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserJpaRepository;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerStorefrontCommandPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class DealerStorefrontCommandAdapter implements DealerStorefrontCommandPort {

    private final UserJpaRepository repository;

    @Override
    @Transactional
    public void saveStorefrontUrl(String userId, String normalizedUrl) {
        log.debug("Saving storefront url '{}' for user '{}'", normalizedUrl, userId);
        repository.updateStorefrontUrl(userId, normalizedUrl);
    }
}
