package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.domain.port.in.car.DealerOfferImportUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Starts the storefront import a dealer asked for at registration, once their account is verified
 * (email link or Google sign-in).
 *
 * <p>Deferred to after commit because the import's worker writes users.storefront_url on its own
 * once the scan succeeds, and must not race the caller's save of the same row. Failure-isolated: a
 * scraper outage or a dead link must never fail verification or sign-up. The dealer can rerun the
 * import from the garage, which shows its progress and outcome.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class RegistrationImportStarter {

    private final DealerOfferImportUseCase dealerOfferImportUseCase;

    void startAfterCommit(String userId, String storefrontUrl) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    dealerOfferImportUseCase.startImport(userId, storefrontUrl);
                    log.info("Started registration storefront import: userId={}, url={}", userId, storefrontUrl);
                } catch (RuntimeException e) {
                    log.warn("Could not start registration storefront import: userId={}, url={}: {}",
                            userId, storefrontUrl, e.getMessage());
                }
            }
        });
    }
}
