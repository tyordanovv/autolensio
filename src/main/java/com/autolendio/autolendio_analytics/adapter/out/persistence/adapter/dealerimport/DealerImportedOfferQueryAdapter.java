package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.dealerimport;

import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.dealer.ImportedOfferProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.DealerImportedOfferRepository;
import com.autolendio.autolendio_analytics.application.dto.dealer.DealerImportedOfferView;
import com.autolendio.autolendio_analytics.domain.port.out.car.DealerImportedOfferQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class DealerImportedOfferQueryAdapter implements DealerImportedOfferQueryPort {

    private final DealerImportedOfferRepository repository;

    @Override
    public List<DealerImportedOfferView> findByUserId(String userId) {
        log.debug("Fetching imported offers for user: {}", userId);
        return repository.findByUserId(userId).stream()
                .map(this::toView)
                .toList();
    }

    @Override
    public Optional<DealerImportedOfferView> findById(String userId, Long id) {
        log.debug("Fetching imported offer id={} for user: {}", id, userId);
        return repository.findByIdAndUserId(id, userId).map(this::toView);
    }

    @Override
    public List<String> findActivePlatformIds(String userId) {
        return repository.findActivePlatformIds(userId);
    }

    private DealerImportedOfferView toView(ImportedOfferProjection p) {
        return new DealerImportedOfferView(
                p.getId(),
                p.getCarOfferId(),
                p.getPlatformId(),
                p.getMake(),
                p.getModel(),
                p.getName(),
                p.getGeneration(),
                p.getYear(),
                p.getKm(),
                p.getPs(),
                p.getFuel(),
                p.getGearbox(),
                p.getAllWheelDrive(),
                p.getLastPrice(),
                Boolean.TRUE.equals(p.getForSale()),
                p.getListedAt(),
                p.getDelistedAt(),
                p.getPhotoUrl(),
                p.getOfferUrl(),
                p.getPurchasePrice(),
                p.getImportedAt()
        );
    }
}
