package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.bestsellercampaign;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.EmailCampaignJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.admin.BestSellerCampaign;
import com.autolendio.autolendio_analytics.domain.model.admin.CampaignKind;
import com.autolendio.autolendio_analytics.domain.port.out.admin.BestSellerCampaignCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.BestSellerCampaignQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class BestSellerCampaignPersistenceAdapter implements BestSellerCampaignCommandPort, BestSellerCampaignQueryPort {

    private final EmailCampaignJpaRepository campaignRepository;

    @Override
    @Transactional
    public void save(BestSellerCampaign campaign) {
        campaignRepository.save(BestSellerCampaignEntityMapper.toEntity(campaign));
    }

    @Override
    @Transactional
    public void deleteById(String id) {
        campaignRepository.deleteById(id);
    }

    @Override
    public Optional<BestSellerCampaign> findById(String id) {
        return campaignRepository.findById(id).map(BestSellerCampaignEntityMapper::toDomain);
    }

    @Override
    public Optional<BestSellerCampaign> findByKindAndPeriod(CampaignKind kind, String period) {
        return campaignRepository.findByKindAndPeriod(kind, period).map(BestSellerCampaignEntityMapper::toDomain);
    }

    @Override
    public List<BestSellerCampaign> findAllOrderByPeriodDesc() {
        return campaignRepository.findAllByOrderByPeriodDesc().stream()
                .map(BestSellerCampaignEntityMapper::toDomain)
                .toList();
    }
}
