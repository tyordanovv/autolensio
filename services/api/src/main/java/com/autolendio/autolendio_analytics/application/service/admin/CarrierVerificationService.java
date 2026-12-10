package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.admin.VerifyCarrierUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Carrier verification is a flag on {@code users}, not its own aggregate — no new port beyond
 * the existing {@code UserQueryPort} is needed, the same way {@code CrmNoteService} reaches
 * {@code users} directly for author names.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CarrierVerificationService implements VerifyCarrierUseCase {

    private final UserQueryPort userQueryPort;

    @Override
    @Transactional
    public void setVerified(String userId, boolean verified) {
        User user = userQueryPort.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId));

        if (!user.isCarrier()) {
            throw new IllegalArgumentException("User is not a carrier account: " + userId);
        }

        userQueryPort.save(user.withCarrierVerified(verified));

        log.info("Admin set carrier '{}' verified={}", userId, verified);
    }
}
