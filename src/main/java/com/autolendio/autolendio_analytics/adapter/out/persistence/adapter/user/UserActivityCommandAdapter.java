package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.user;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserJpaRepository;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserActivityCommandPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
@RequiredArgsConstructor
public class UserActivityCommandAdapter implements UserActivityCommandPort {

    private final UserJpaRepository repository;

    @Override
    @Transactional
    public void touchLastSeen(String userId, Instant now, Instant staleBefore) {
        repository.touchLastSeen(userId, now, staleBefore);
    }
}
