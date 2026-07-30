package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.dealerimport;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.DealerImportedOfferRepository;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerImportedOfferCommandPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class DealerImportedOfferCommandAdapter implements DealerImportedOfferCommandPort {

    private final DealerImportedOfferRepository repository;

    @Override
    @Transactional
    public void upsert(String userId, Long carOfferId, String photoUrl, String offerUrl) {
        log.debug("Upserting dealer-imported offer mapping: user='{}', carOfferId={}", userId, carOfferId);
        repository.upsert(userId, carOfferId, photoUrl, offerUrl);
    }

    @Override
    @Transactional
    public boolean updatePurchasePrice(String userId, Long id, Integer purchasePrice) {
        log.debug("Updating purchase price for imported offer id={}, user='{}'", id, userId);
        return repository.updatePurchasePrice(id, userId, purchasePrice) > 0;
    }
}
