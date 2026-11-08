package com.autolendio.autolendio_analytics.adapter.in.batch;

import com.autolendio.autolendio_analytics.domain.port.in.admin.BestSellerCampaignUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BestSellerCampaignJob {

    private final BestSellerCampaignUseCase bestSellerCampaignUseCase;

    @Scheduled(cron = "0 0 6 1 * *")
    public void run() {
        bestSellerCampaignUseCase.generateForCurrentMonth();
    }
}
